package tech.genna.TY3.service.attempt;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real persistence contracts: policy is fixed at start and history/result read the saved decimal total. */
class PartialCreditIntegrationTest extends AttemptIntegrationTest {
    void multipleSource() {
        var source=json.readTree(jdbc.queryForObject("SELECT result_json FROM quizzes WHERE id=?",String.class,quiz));
        var question=(tools.jackson.databind.node.ObjectNode)source.get("questions").get(0);
        question.put("type","multiple_choice");
        ((tools.jackson.databind.node.ArrayNode)question.get("correctOptionIds")).add(y.toString());
        jdbc.update("UPDATE quizzes SET result_json=? WHERE id=?",source.toString(),quiz);
    }
    @Test void partialResultPersistsAcrossReplayHistoryAndSourceDeletion() throws Exception {
        multipleSource();UUID id=start();String path="/api/attempts/"+id;
        assertEquals(AttemptScorer.PARTIAL_POLICY,json.readTree(jdbc.queryForObject("SELECT answers_json FROM attempts WHERE id=?",String.class,id)).path(AttemptScorer.POLICY_FIELD).asText());
        call(token,"PUT",path+"/answers/"+q,Map.of("selectedOptionIds",List.of(x)),200);
        var complete=json.readTree(call(token,"POST",path+"/complete",null,200).body());
        assertEquals(0.5,complete.path("score").asDouble());assertEquals(50,complete.path("scorePercent").asDouble());
        assertEquals(0,complete.path("correctCount").asInt());assertEquals(1,complete.path("incorrectCount").asInt());
        assertEquals(complete,json.readTree(call(token,"POST",path+"/complete",null,200).body()));
        var result=call(token,"GET",path+"/result",null,200);
        assertEquals(0.5,json.readTree(result.body()).path("items").get(0).path("score").asDouble());
        var history=json.readTree(call(token,"GET","/api/attempts",null,200).body());
        assertEquals(0.5,history.path("items").get(0).path("score").asDouble());
        call(token,"DELETE","/api/quizzes/"+quiz,null,204);
        assertEquals(result.body(),call(token,"GET",path+"/result",null,200).body());
    }
    @Test void legacyAttemptWithoutPolicyRemainsExactInCompletionResultAndHistory() throws Exception {
        multipleSource();UUID id=start();String path="/api/attempts/"+id;
        // Emulates an existing pre-upgrade row, not a production migration or historical recomputation.
        jdbc.update("UPDATE attempts SET answers_json='{}' WHERE id=?",id);
        call(token,"PUT",path+"/answers/"+q,Map.of("selectedOptionIds",List.of(x)),200);
        var completed=json.readTree(call(token,"POST",path+"/complete",null,200).body());
        assertEquals(0,completed.path("score").asDouble());
        var before=call(token,"GET",path+"/result",null,200);
        assertEquals(0,json.readTree(before.body()).path("items").get(0).path("score").asDouble());
        assertEquals(0,json.readTree(call(token,"GET","/api/attempts",null,200).body()).path("items").get(0).path("score").asDouble());
        assertEquals(completed,json.readTree(call(token,"POST",path+"/complete",null,200).body()));
        assertEquals(before.body(),call(token,"GET",path+"/result",null,200).body());
        UUID repeated=start();assertNotEquals(id,repeated);
        call(token,"PUT","/api/attempts/"+repeated+"/answers/"+q,Map.of("selectedOptionIds",List.of(x)),200);
        assertEquals(0.5,json.readTree(call(token,"POST","/api/attempts/"+repeated+"/complete",null,200).body()).path("score").asDouble());
        assertEquals(before.body(),call(token,"GET",path+"/result",null,200).body());
    }
}
