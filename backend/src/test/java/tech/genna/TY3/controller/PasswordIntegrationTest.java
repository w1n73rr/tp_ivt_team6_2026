package tech.genna.TY3.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import tech.genna.TY3.service.file.FileStorageService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.*;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** No request/response logging: credentials stay in memory, including on assertion failures. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "spring.config.import=")
@ActiveProfiles("test")
class PasswordIntegrationTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean FileStorageService storage;
    final HttpClient http = HttpClient.newHttpClient();
    final JsonMapper json = JsonMapper.builder().build();

    HttpResponse<String> call(String method, String path, String token, Object body, int expected) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.header("Content-Type", "application/json");
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), method + " " + path);
        return response;
    }
    String login(String username, String password, int expected) throws Exception {
        var response = call("POST", "/api/auth/login", null, Map.of("username", username, "password", password), expected);
        return expected == 200 ? json.readTree(response.body()).get("token").asText() : null;
    }
    void active(String... tokens) throws Exception {
        for (String token : tokens) call("GET", "/api/users/me", token, null, 200);
    }

    @Test void refusalsPreserveBothSessionsAndSuccessRevokesOnlyOwnersSessions() throws Exception {
        String owner = "pw-" + UUID.randomUUID(), other = "pw-" + UUID.randomUUID();
        String oldPassword = " old password ", next = " new password ";
        try {
            for (String name : new String[]{owner, other}) {
                call("POST", "/api/auth/register", null,
                        Map.of("username", name, "email", name + "@example.invalid", "password", oldPassword), 200);
            }
            String first = login(owner, oldPassword, 200), second = login(owner, oldPassword, 200);
            String unrelated = login(other, oldPassword, 200);
            assertFalse(first.equals(second), "Separate logins must issue distinct tokens");
            var profile = json.readTree(call("GET", "/api/users/me", first, null, 200).body());
            assertEquals(owner, profile.get("username").asText());
            assertFalse(profile.has("password"));
            call("GET", "/api/users/me", null, null, 401);
            call("PUT", "/api/users/me/password", null, Map.of("currentPassword", oldPassword, "newPassword", next), 401);
            String[][] refusals = {{"wrong", next, "CURRENT_PASSWORD_INVALID"},
                    {oldPassword, "short", "PASSWORD_POLICY_VIOLATION"},
                    {oldPassword, "x".repeat(101), "PASSWORD_POLICY_VIOLATION"},
                    {oldPassword, "      ", "PASSWORD_POLICY_VIOLATION"},
                    {oldPassword, oldPassword, "PASSWORD_UNCHANGED"}};
            for (String[] refusal : refusals) {
                var response = call("PUT", "/api/users/me/password", first,
                        Map.of("currentPassword", refusal[0], "newPassword", refusal[1]), 400);
                assertEquals(refusal[2], json.readTree(response.body()).get("code").asText());
                active(first, second);
                login(owner, oldPassword, 200);
                login(owner, next, 401);
            }
            call("PUT", "/api/users/me/password", first,
                    Map.of("currentPassword", oldPassword, "newPassword", next, "userId", other), 400);
            active(first, second);
            var success = call("PUT", "/api/users/me/password", first,
                    Map.of("currentPassword", oldPassword, "newPassword", next), 204);
            assertTrue(success.body().isEmpty());
            for (String token : new String[]{first, second}) {
                call("GET", "/api/users/me", token, null, 401);
                call("GET", "/api/quizzes", token, null, 401);
                call("GET", "/api/materials", token, null, 401);
                call("PUT", "/api/users/me/password", token, Map.of("currentPassword", next, "newPassword", oldPassword), 401);
            }
            login(owner, oldPassword, 401);
            login(owner, next.trim(), 401);
            active(login(owner, next, 200), unrelated);
            call("GET", "/api/quizzes", unrelated, null, 200);
        } finally {
            jdbc.update("DELETE FROM users WHERE username IN (?, ?)", owner, other);
        }
    }

    @Test void boundaryPasswordsWorkWithLegacyAccountAndRevokeBothSessions() throws Exception {
        String owner = "pw-" + UUID.randomUUID();
        String current = " old password ";
        try {
            call("POST", "/api/auth/register", null,
                    Map.of("username", owner, "email", owner + "@example.invalid", "password", current), 200);
            // Existing accounts have a raw BCrypt hash. Changing one requires no schema migration.
            jdbc.update("UPDATE users SET password = ? WHERE username = ?",
                    new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode(current), owner);
            for (String next : new String[]{" " + "x".repeat(98) + " ", "new123", " " + "я".repeat(98) + " "}) {
                String first = login(owner, current, 200), second = login(owner, current, 200);
                var response = call("PUT", "/api/users/me/password", first,
                        Map.of("currentPassword", current, "newPassword", next), 204);
                assertTrue(response.body().isEmpty());
                call("GET", "/api/users/me", first, null, 401);
                call("GET", "/api/users/me", second, null, 401);
                login(owner, current, 401);
                if (!next.equals(next.trim())) login(owner, next.trim(), 401);
                active(login(owner, next, 200));
                current = next;
            }
        } finally {
            jdbc.update("DELETE FROM users WHERE username = ?", owner);
        }
    }
}
