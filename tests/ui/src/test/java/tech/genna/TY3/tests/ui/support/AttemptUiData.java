package tech.genna.TY3.tests.ui.support;

import org.openqa.selenium.json.Json;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/** Own synthetic account and resources for one UI scenario. Secrets stay in memory. */
public final class AttemptUiData {
    private static final Json JSON = new Json();
    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(10)).build();
    private final String origin;
    private final org.openqa.selenium.WebDriver browser;
    private final List<Map<String, Object>> requests = new ArrayList<>();
    private String token;
    private String username;
    private String materialId;
    private String quizId;
    private String quizName;
    private boolean jobPending;

    public AttemptUiData(String baseUrl) { this(baseUrl, null); }

    public AttemptUiData(String baseUrl, org.openqa.selenium.WebDriver browser) {
        origin = origin(baseUrl);
        this.browser = browser;
    }

    public static String origin(String input) {
        URI uri;
        try { uri = URI.create(input); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("Invalid HTTP(S) origin"); }
        if (uri.getScheme() == null || !Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null ||
                uri.getRawUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null ||
                !Set.of("", "/").contains(uri.getPath())) {
            throw new IllegalArgumentException("Use an HTTP(S) origin without credentials, path, query or fragment");
        }
        return uri.getScheme() + "://" + uri.getRawAuthority();
    }

    public static String attemptId(String baseUrl, String pageUrl) {
        URI page = URI.create(pageUrl);
        if (!origin(baseUrl).equals(page.getScheme() + "://" + page.getRawAuthority())) {
            throw new AssertionError("Attempt page belongs to another origin");
        }
        String[] parts = page.getPath().split("/");
        if (parts.length != 3 || !parts[1].equals("attempts")) throw new AssertionError("Expected attempt page");
        try { return UUID.fromString(parts[2]).toString(); }
        catch (IllegalArgumentException ex) { throw new AssertionError("Attempt page has an invalid ID"); }
    }

    public void create() throws Exception {
        username = "qa108_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        quizName = "QA108 " + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> account = json("POST", "/api/auth/register", Map.of(
                "username", username, "email", username + "@example.org", "password", UUID.randomUUID() + "Aa1!"), 200);
        token = Objects.toString(account.get("token"), "");
        if (token.isBlank()) throw new AssertionError("Synthetic registration returned no session");
        upload();
        Map<String, Object> job = json("POST", "/api/quizzes", Map.of("materialId", materialId,
                "name", quizName, "questionCount", 5, "difficulty", "MEDIUM", "questionType", "SINGLE_CHOICE"), 202);
        String jobId = uuid(job.get("id"));
        jobPending = true;
        Instant deadline = Instant.now().plusSeconds(360);
        while (Instant.now().isBefore(deadline)) {
            Map<String, Object> state = json("GET", "/api/generation-jobs/" + jobId, null, 200);
            String status = Objects.toString(state.get("status"));
            if (status.equals("COMPLETED")) {
                quizId = uuid(state.get("quizId"));
                jobPending = false;
                return;
            }
            if (!Set.of("QUEUED", "RUNNING").contains(status)) {
                jobPending = false;
                throw new AssertionError("Synthetic quiz generation failed; inspect stand availability and ML configuration");
            }
            Thread.sleep(500);
        }
        throw new AssertionError("Synthetic quiz generation timed out");
    }

    private void upload() throws Exception {
        byte[] lecture;
        try (var input = AttemptUiData.class.getResourceAsStream("/attempt-passing/lecture.txt")) {
            if (input == null) throw new IllegalStateException("Synthetic lecture resource is missing");
            lecture = input.readAllBytes();
        }
        String boundary = "qa108-" + UUID.randomUUID();
        var content = new ByteArrayOutputStream();
        content.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"metadata\"; filename=\"metadata.json\"\r\nContent-Type: application/json\r\n\r\n" +
                JSON.toJson(Map.of("name", quizName + " lecture", "subjectName", "QA108 synthetic")) +
                "\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"qa108.txt\"\r\nContent-Type: text/plain\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        content.write(lecture);
        content.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        Map<String, Object> response = send("POST", "/api/materials", content.toByteArray(), "multipart/form-data; boundary=" + boundary, 201);
        materialId = uuid(map(response.get("material")).get("id"));
    }

    public void installSession(org.openqa.selenium.WebDriver driver) {
        try {
            ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                    "sessionStorage.setItem('exam-ai-session', JSON.stringify({token: arguments[0], username: arguments[1]}))", token, username);
        } catch (RuntimeException ex) {
            throw new AssertionError("Cannot initialize the isolated browser session");
        }
    }

    public void cleanup() throws Exception {
        if (token == null || jobPending) return;
        if (quizId != null) json("DELETE", "/api/quizzes/" + quizId, null, 204);
        if (materialId != null) json("DELETE", "/api/materials/" + materialId, null, 204);
        token = null;
    }

    public String quizName() { return quizName; }
    public List<Map<String, Object>> requests() { return List.copyOf(requests); }

    private Map<String, Object> json(String method, String path, Object body, int status) throws Exception {
        return send(method, path, body == null ? null : JSON.toJson(body).getBytes(StandardCharsets.UTF_8), "application/json", status);
    }

    private Map<String, Object> send(String method, String path, byte[] body, String contentType, int expected) throws Exception {
        var row = new LinkedHashMap<String, Object>();
        row.put("method", method);
        row.put("path", path);
        row.put("expected", expected);
        requests.add(row);
        if (browser != null) return sendInBrowser(method, path, body, contentType, expected, row);
        var builder = HttpRequest.newBuilder(URI.create(origin + path)).timeout(Duration.ofSeconds(30));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (method.equals("POST")) builder.header("Idempotency-Key", UUID.randomUUID().toString());
        if (body != null) builder.header("Content-Type", contentType);
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
        HttpResponse<String> response;
        try { response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)); }
        catch (Exception ex) {
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            String failure = ex.getClass().getSimpleName();
            row.put("actual", "unavailable");
            row.put("failure", failure);
            throw new AssertionError("Stand unavailable during " + method + " " + path + " (" + failure + ")");
        }
        row.put("actual", response.statusCode());
        if (response.statusCode() != expected) throw new AssertionError(method + " " + path + ": expected " + expected + ", actual " + response.statusCode());
        if (expected == 204) return Map.of();
        try { return JSON.toType(response.body(), Map.class); }
        catch (RuntimeException ex) { throw new AssertionError("Stand returned invalid JSON during " + method + " " + path); }
    }

    private Map<String, Object> sendInBrowser(String method, String path, byte[] body, String contentType,
                                               int expected, Map<String, Object> row) {
        var headers = new LinkedHashMap<String, String>();
        if (token != null) headers.put("Authorization", "Bearer " + token);
        if (method.equals("POST")) headers.put("Idempotency-Key", UUID.randomUUID().toString());
        if (body != null) headers.put("Content-Type", contentType);
        Object value;
        try {
            value = ((org.openqa.selenium.JavascriptExecutor) browser).executeAsyncScript("""
                    const [path, method, headers, body, done] = arguments;
                    fetch(path, {method, headers, body, credentials: 'omit', redirect: 'error'})
                      .then(async response => done({status: response.status, body: await response.text()}))
                      .catch(() => done({status: 0, body: ''}));
                    """, path, method, headers, body == null ? null : new String(body, StandardCharsets.UTF_8));
        } catch (RuntimeException ex) {
            row.put("actual", "unavailable");
            row.put("failure", ex.getClass().getSimpleName());
            throw new AssertionError("Browser request failed during " + method + " " + path);
        }
        Map<String, Object> response = map(value);
        int status = ((Number) response.get("status")).intValue();
        row.put("actual", status == 0 ? "unavailable" : status);
        if (status != expected) throw new AssertionError(method + " " + path + ": expected " + expected + ", actual " + status);
        if (expected == 204) return Map.of();
        try { return JSON.toType(Objects.toString(response.get("body"), ""), Map.class); }
        catch (RuntimeException ex) { throw new AssertionError("Stand returned invalid JSON during " + method + " " + path); }
    }
    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        if (!(value instanceof Map)) throw new AssertionError("Missing synthetic material");
        return (Map<String, Object>) value;
    }
    private static String uuid(Object value) {
        try { return UUID.fromString(Objects.toString(value, "")).toString(); }
        catch (IllegalArgumentException ex) { throw new AssertionError("Stand returned an invalid synthetic resource ID"); }
    }
}
