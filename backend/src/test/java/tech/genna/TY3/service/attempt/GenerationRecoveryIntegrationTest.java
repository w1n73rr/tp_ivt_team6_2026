package tech.genna.TY3.service.attempt;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GenerationRecoveryIntegrationTest extends AttemptIntegrationTest {
    @Test void onlyOwnerSeesRecoveryWithoutPrivateMaterialOrModelText() throws Exception {
        var response = call(token, "GET", "/api/generation-jobs", null, 200);
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        var items = json.readTree(response.body()).path("items");
        assertEquals(1, items.size());
        assertEquals(job.toString(), items.get(0).path("job").path("id").asText());
        assertEquals(5, items.get(0).path("parameters").path("questionCount").asInt());
        assertFalse(response.body().contains("correctOptionIds"));
        assertFalse(response.body().contains("request_json"));
        assertEquals(0, json.readTree(call(otherToken, "GET", "/api/generation-jobs", null, 200).body()).path("items").size());
        call(null, "GET", "/api/generation-jobs", null, 401);
    }
}
