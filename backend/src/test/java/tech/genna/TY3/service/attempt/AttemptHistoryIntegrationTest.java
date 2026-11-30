package tech.genna.TY3.service.attempt;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AttemptHistoryIntegrationTest extends AttemptIntegrationTest {
    @Test void deletingMaterialKeepsQuizAndCompletedResult() throws Exception {
        UUID material=jdbc.queryForObject("SELECT material_id FROM generation_jobs WHERE id=?",UUID.class,job);
        UUID subject=UUID.randomUUID(), file=UUID.randomUUID();
        jdbc.update("INSERT INTO subjects(id,user_id,name) VALUES (?,?,'History source')",subject,owner);
        try {
            jdbc.update("""
                    INSERT INTO materials(id,user_id,subject_id,title,file_id,original_filename,file_type,size_bytes,status,created_at)
                    VALUES (?,?,?,'History source',?,'history.txt','TXT',1,'STORED',now())
                    """,material,owner,subject,file);
            UUID id=start();
            call(token,"POST","/api/attempts/"+id+"/complete",null,200);
            String result=call(token,"GET","/api/attempts/"+id+"/result",null,200).body();
            call(token,"DELETE","/api/materials/"+material,null,204);
            call(token,"GET","/api/quizzes/"+quiz,null,200);
            assertEquals(result,call(token,"GET","/api/attempts/"+id+"/result",null,200).body());
            var item=json.readTree(call(token,"GET","/api/attempts",null,200).body()).path("items").get(0);
            assertTrue(item.path("quizAvailable").asBoolean());
        } finally {
            jdbc.update("DELETE FROM material_file_cleanup WHERE file_id=?",file);
            jdbc.update("DELETE FROM materials WHERE id=?",material);
            jdbc.update("DELETE FROM subjects WHERE id=?",subject);
        }
    }
    @Test void historyIsCompletedOwnedStableAndKeepsRepeats() throws Exception {
        call(null,"GET","/api/attempts",null,401);
        assertEquals(0,json.readTree(call(token,"GET","/api/attempts",null,200).body()).path("totalElements").asLong());
        UUID first=start();
        assertTrue(json.readTree(call(token,"GET","/api/attempts",null,200).body()).path("items").isEmpty());
        call(token,"POST","/api/attempts/"+first+"/complete",null,200);
        UUID second=start();
        call(token,"POST","/api/attempts/"+second+"/complete",null,200);
        UUID abandoned=start();
        jdbc.update("UPDATE attempts SET status='ABANDONED' WHERE id=?",abandoned);
        UUID active=start();
        var ordered=json.readTree(call(token,"GET","/api/attempts",null,200).body());
        assertEquals(second.toString(),ordered.path("items").get(0).path("id").asText());
        assertEquals(2,ordered.path("totalElements").asInt());
        // Tie-break uses PostgreSQL UUID ordering, independent of start/insertion order.
        jdbc.update("UPDATE attempts SET completed_at='2026-01-01T00:00:00Z' WHERE id IN (?,?)",first,second);
        var expected=List.of(first.toString(),second.toString()).stream().sorted(Comparator.reverseOrder()).toList();
        var response=call(token,"GET","/api/attempts?userId="+other+"&status=IN_PROGRESS",null,200);
        var history=json.readTree(response.body());
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        for(int i=0;i<2;i++) {
            var item=history.path("items").get(i);
            assertEquals(expected.get(i),item.path("id").asText());
            assertEquals("Snapshot",item.path("quiz").path("name").asText());
            assertEquals(0,item.path("score").asInt());
            assertTrue(item.path("quizAvailable").asBoolean());
            assertTrue(item.has("completedAt"));
        }
        assertFalse(response.body().contains("correctOptionIds"));
        assertFalse(response.body().contains(active.toString()));
        var foreign=json.readTree(call(otherToken,"GET","/api/attempts?userId="+owner,null,200).body());
        assertTrue(foreign.path("items").isEmpty());
        assertEquals(0,foreign.path("totalElements").asLong());
        var page=json.readTree(call(token,"GET","/api/attempts?page=1&size=1",null,200).body());
        assertEquals(expected.get(1),page.path("items").get(0).path("id").asText());
        assertEquals(2,page.path("totalElements").asLong());
        var beyond=json.readTree(call(token,"GET","/api/attempts?page=2147483647&size=100",null,200).body());
        assertTrue(beyond.path("items").isEmpty());
        assertEquals(2,beyond.path("totalElements").asLong());
        for(String query:List.of("page=-1","size=0","size=101","page=bad","size=2147483648"))
            call(token,"GET","/api/attempts?"+query,null,400);
    }

    @Test void deletingQuizPreservesHistoryAndResultAndPreventsRetry() throws Exception {
        UUID id=start();
        call(token,"POST","/api/attempts/"+id+"/complete",null,200);
        String path="/api/attempts/"+id+"/result";
        String before=call(token,"GET",path,null,200).body();
        call(otherToken,"DELETE","/api/quizzes/"+quiz,null,404);
        call(token,"DELETE","/api/quizzes/"+quiz,null,204);
        assertEquals(before,call(token,"GET",path,null,200).body());
        call(otherToken,"GET",path,null,404);
        call(token,"GET","/api/attempts/not-a-uuid/result",null,400);
        var items=json.readTree(call(token,"GET","/api/attempts",null,200).body()).path("items");
        assertEquals(1,items.size());
        assertEquals(id.toString(),items.get(0).path("id").asText());
        assertFalse(items.get(0).path("quizAvailable").asBoolean());
        assertEquals("Snapshot",items.get(0).path("quiz").path("name").asText());
        call(token,"POST","/api/quizzes/"+quiz+"/attempts",null,404);
    }
}
