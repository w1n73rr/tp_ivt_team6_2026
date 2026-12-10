package tech.genna.TY3.service.attempt;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PartialCreditScorerTest {
    final JsonMapper json=JsonMapper.builder().build();
    JsonNode questions(String type,List<String> correct) {
        return json.valueToTree(List.of(Map.of("id","q","type",type,"correctOptionIds",correct)));
    }
    ObjectNode answers(List<String> selected,boolean partial) {
        var result=json.createObjectNode();
        if(partial) result.put(AttemptScorer.POLICY_FIELD,AttemptScorer.PARTIAL_POLICY);
        result.set("q",json.valueToTree(Map.of("selectedOptionIds",selected)));
        return result;
    }
    @Test void earnsFractionsWithoutCountingThemAsFullyCorrect() {
        for(var sample:List.of(new Object[]{List.of("a","b"),List.of("a"),0.5,50.0},
                new Object[]{List.of("a","b","c"),List.of("a"),1.0/3,33.3},
                new Object[]{List.of("a","b","c"),List.of("a","b"),2.0/3,66.7})) {
            var score=AttemptScorer.score(questions("multiple_choice",(List<String>)sample[0]),answers((List<String>)sample[1],true));
            assertEquals((double)sample[2],score.points(),1e-14);
            assertEquals((double)sample[3],score.percent());
            assertEquals(0,score.correct());assertEquals(1,score.incorrect());assertEquals(0,score.skipped());
        }
    }
    @Test void anyIncorrectSelectionZerosTheWholeQuestionIncludingAllOptions() {
        for(var selected:List.of(List.of("a","wrong"),List.of("a","b","wrong"),List.of("wrong"))) {
            var score=AttemptScorer.score(questions("multiple_choice",List.of("a","b")),answers(selected,true));
            assertEquals(0,score.points());assertEquals(1,score.incorrect());
        }
    }
    @Test void duplicatesNeverIncreaseCreditAndMissingOrEmptyMeansSkipped() {
        var q=questions("multiple_choice",List.of("a","b"));
        assertEquals(0.5,AttemptScorer.score(q,answers(List.of("a","a"),true)).points());
        assertEquals(1,AttemptScorer.score(q,answers(List.of(),true)).skipped());
        var missing=json.createObjectNode().put(AttemptScorer.POLICY_FIELD,AttemptScorer.PARTIAL_POLICY);
        assertEquals(1,AttemptScorer.score(q,missing).skipped());
    }
    @Test void exactSingleAndTrueFalseRulesAreUnchangedAndFullMultipleCountsCorrect() {
        for(String type:List.of("single_choice","true_false","multiple_choice")) {
            var q=questions(type,List.of("a"));
            assertEquals(1,AttemptScorer.score(q,answers(List.of("a"),true)).correct());
            assertEquals(0,AttemptScorer.score(q,answers(List.of("b"),true)).points());
        }
        var full=AttemptScorer.score(questions("multiple_choice",List.of("a","b")),answers(List.of("b","a"),true));
        assertEquals(1,full.correct());assertEquals(1,full.points());
    }
    @Test void thirdsAreNotRoundedBeforeSummation() {
        var q=json.readTree("[{\"id\":\"q1\",\"type\":\"multiple_choice\",\"correctOptionIds\":[\"a\",\"b\",\"c\"]},{\"id\":\"q2\",\"type\":\"multiple_choice\",\"correctOptionIds\":[\"a\",\"b\",\"c\"]}]");
        var a=json.readTree("{\"_scoringPolicy\":\"PARTIAL_CREDIT_V1\",\"q1\":{\"selectedOptionIds\":[\"a\"]},\"q2\":{\"selectedOptionIds\":[\"a\",\"b\"]}}");
        var score=AttemptScorer.score(q,a);
        assertEquals(1,score.points(),1e-14);assertEquals(50,score.percent());assertEquals(2,score.incorrect());
    }
    @Test void oldSnapshotKeepsExactScoringAndPreviousRounding() {
        var q=questions("multiple_choice",List.of("a","b"));
        assertEquals(0,AttemptScorer.score(q,answers(List.of("a"),false)).points());
        assertEquals(1,AttemptScorer.score(q,answers(List.of("a","b"),false)).points());
        var unknown=answers(List.of("a"),false).put(AttemptScorer.POLICY_FIELD,"unknown");
        assertEquals(0,AttemptScorer.score(q,unknown).points());
    }
}
