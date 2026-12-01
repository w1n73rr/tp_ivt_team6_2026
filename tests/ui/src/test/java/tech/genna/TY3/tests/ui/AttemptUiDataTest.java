package tech.genna.TY3.tests.ui;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.json.Json;
import tech.genna.TY3.tests.ui.support.AttemptUiData;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AttemptUiDataTest {
    private static final String ID = "11111111-1111-4111-8111-111111111111";

    @Test
    void normalizesHttpOrigin() {
        assertEquals("http://localhost:3000", AttemptUiData.origin("http://localhost:3000/"));
        assertEquals("https://example.org", AttemptUiData.origin("https://example.org"));
    }

    @Test
    void rejectsCredentialsAndNonOriginUrls() {
        for (String url : List.of("http://user:secret@example.org", "http://example.org/login", "http://example.org?key=secret",
                "http://example.org#secret", "file:///tmp/test", "relative")) {
            assertThrows(IllegalArgumentException.class, () -> AttemptUiData.origin(url));
        }
    }

    @Test
    void readsAttemptIdOnlyFromOwnAttemptPage() {
        assertEquals(ID, AttemptUiData.attemptId("http://localhost:3000", "http://localhost:3000/attempts/" + ID));
    }

    @Test
    void rejectsOtherOriginAndWrongAttemptRoutes() {
        for (String page : List.of("http://example.org/attempts/" + ID, "http://localhost:3001/attempts/" + ID,
                "http://localhost:3000/attempts/" + ID + "/result", "http://localhost:3000/attempts/invalid")) {
            assertThrows(AssertionError.class, () -> AttemptUiData.attemptId("http://localhost:3000", page));
        }
    }

    @Test
    void preparationAndCleanupAuditContainNoCredentialsOrResponseBodies() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var upgradeRequested = new java.util.concurrent.atomic.AtomicBoolean();
        server.createContext("/", exchange -> {
            upgradeRequested.set(upgradeRequested.get() || exchange.getRequestHeaders().containsKey("Upgrade"));
            String path = exchange.getRequestURI().getPath();
            exchange.getRequestBody().readAllBytes();
            int status = 200;
            String response;
            if (exchange.getRequestMethod().equals("DELETE")) {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
                return;
            }
            if (path.equals("/api/auth/register")) response = "{\"token\":\"unit-secret-token\"}";
            else if (path.equals("/api/materials")) { status = 201; response = "{\"material\":{\"id\":\"" + ID + "\"}}"; }
            else if (path.equals("/api/quizzes")) { status = 202; response = "{\"id\":\"" + ID + "\"}"; }
            else response = "{\"status\":\"COMPLETED\",\"quizId\":\"" + ID + "\"}";
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        try {
            var fixture = new AttemptUiData("http://127.0.0.1:" + server.getAddress().getPort());
            fixture.create();
            fixture.cleanup();
            assertEquals(6, fixture.requests().size());
            assertFalse(upgradeRequested.get(), "Stand setup must use plain HTTP/1.1 without h2c upgrade");
            String audit = new Json().toJson(fixture.requests());
            for (String secret : List.of("unit-secret-token", "Authorization", "password", "username", "email", "selectedOptionIds")) {
                assertFalse(audit.contains(secret));
            }
        } finally { server.stop(0); }
    }

    @Test
    void failedHttpResponseBodyIsNotIncludedInException() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] bytes = "secret-response-password".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(401, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start();
        try {
            var fixture = new AttemptUiData("http://127.0.0.1:" + server.getAddress().getPort());
            var error = assertThrows(AssertionError.class, fixture::create);
            assertFalse(error.getMessage().contains("secret-response-password"));
        } finally { server.stop(0); }
    }

    @Test
    void browserPreparationUsesSameOriginAndKeepsCredentialsOutOfAudit() throws Exception {
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        org.openqa.selenium.WebDriver driver = browser((script, args) -> {
            assertTrue(script.contains("credentials: 'omit'"));
            String path = (String) args[0];
            String method = (String) args[1];
            assertTrue(path.startsWith("/api/"));
            calls.incrementAndGet();
            if (method.equals("DELETE")) return java.util.Map.of("status", 204, "body", "");
            if (path.equals("/api/auth/register")) return java.util.Map.of("status", 200, "body", "{\"token\":\"browser-unit-secret\"}");
            if (path.equals("/api/materials")) return java.util.Map.of("status", 201, "body", "{\"material\":{\"id\":\"" + ID + "\"}}");
            if (path.equals("/api/quizzes")) return java.util.Map.of("status", 202, "body", "{\"id\":\"" + ID + "\"}");
            return java.util.Map.of("status", 200, "body", "{\"status\":\"COMPLETED\",\"quizId\":\"" + ID + "\"}");
        });
        var fixture = new AttemptUiData("https://example.org", driver);
        fixture.create();
        fixture.cleanup();
        assertEquals(6, calls.get());
        String audit = new Json().toJson(fixture.requests());
        assertFalse(audit.contains("browser-unit-secret"));
        assertFalse(audit.contains("password"));
        assertFalse(audit.contains("Authorization"));
    }

    @Test
    void browserNetworkFailureDoesNotExposeReturnedBody() {
        var driver = browser((script, args) -> java.util.Map.of("status", 0, "body", "private-error-body"));
        var fixture = new AttemptUiData("https://example.org", driver);
        var error = assertThrows(AssertionError.class, fixture::create);
        assertFalse(error.getMessage().contains("private-error-body"));
        assertEquals("unavailable", fixture.requests().get(0).get("actual"));
    }

    private static org.openqa.selenium.WebDriver browser(java.util.function.BiFunction<String, Object[], Object> execute) {
        return (org.openqa.selenium.WebDriver) java.lang.reflect.Proxy.newProxyInstance(
                AttemptUiDataTest.class.getClassLoader(),
                new Class<?>[]{org.openqa.selenium.WebDriver.class, org.openqa.selenium.JavascriptExecutor.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("executeAsyncScript")) return execute.apply((String) args[0], (Object[]) args[1]);
                    throw new UnsupportedOperationException("Unexpected WebDriver operation");
                });
    }}
