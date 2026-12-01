package tech.genna.TY3.service.attempt;

import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class DashboardIntegrationTest extends AttemptIntegrationTest {
    @Test void ownerCountersRepeatsDeletionAndCalendarBoundaries() throws Exception {
        call(null,"GET","/api/dashboard",null,401);
        var response=call(token,"GET","/api/dashboard?timezone=Europe/Samara&userId="+other,null,200);
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        var before=json.readTree(response.body());
        assertEquals(1,before.path("quizCount").asInt());
        assertEquals(1,before.path("questionCount").asInt());
        assertEquals(0,before.path("completedAttemptCount").asInt());
        assertEquals(7,before.path("activity").size());
        UUID first=start();call(token,"POST","/api/attempts/"+first+"/complete",null,200);
        UUID second=start();call(token,"POST","/api/attempts/"+second+"/complete",null,200);
        start(); // Active attempt must not be counted.
        var today=LocalDate.now(ZoneId.of("Europe/Samara"));
        var midnight=today.atStartOfDay(ZoneId.of("Europe/Samara")).toOffsetDateTime();
        jdbc.update("UPDATE attempts SET completed_at=? WHERE id=?",midnight,first);
        jdbc.update("UPDATE attempts SET completed_at=? WHERE id=?",midnight.minusSeconds(1),second);
        var data=json.readTree(call(token,"GET","/api/dashboard?timezone=Europe/Samara",null,200).body());
        assertEquals(2,data.path("completedAttemptCount").asInt());
        assertEquals(1,data.path("activity").get(6).path("completedAttempts").asInt());
        assertEquals(1,data.path("activity").get(5).path("completedAttempts").asInt());
        assertEquals(today.toString(),data.path("activity").get(6).path("date").asText());
        var foreign=json.readTree(call(otherToken,"GET","/api/dashboard",null,200).body());
        assertEquals(0,foreign.path("quizCount").asInt());assertEquals(0,foreign.path("completedAttemptCount").asInt());
        call(token,"DELETE","/api/quizzes/"+quiz,null,204);
        data=json.readTree(call(token,"GET","/api/dashboard",null,200).body());
        assertEquals(0,data.path("quizCount").asInt());assertEquals(0,data.path("questionCount").asInt());
        assertEquals(2,data.path("completedAttemptCount").asInt());
        call(token,"GET","/api/dashboard?timezone=Invalid/Zone",null,400);
    }
}
