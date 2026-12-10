package tech.genna.TY3.service.attempt;

import tools.jackson.databind.JsonNode;
import java.math.*;
import java.util.*;

/** Server-side scoring; the immutable attempt metadata fixes its scoring policy. */
public final class AttemptScorer {
    private AttemptScorer() {}
    public static final String POLICY_FIELD = "_scoringPolicy";
    public static final String PARTIAL_POLICY = "PARTIAL_CREDIT_V1";
    public record Score(int total,int correct,int incorrect,int skipped,double percent,double points) {
        public Score(int total,int correct,int incorrect,int skipped,double percent) {
            this(total,correct,incorrect,skipped,percent,correct);
        }
    }
    public static boolean partialPolicy(JsonNode answers) {
        return PARTIAL_POLICY.equals(answers.path(POLICY_FIELD).asText());
    }
    public static Score score(JsonNode questions,JsonNode answers) {
        int correct=0,skipped=0;
        BigDecimal points=BigDecimal.ZERO;
        if(!questions.isArray() || questions.isEmpty()) throw new IllegalStateException("INVALID_ATTEMPT_SNAPSHOT");
        boolean partial=partialPolicy(answers);
        for(var q:questions) {
            var answer=answers.path(q.path("id").asText()).path("selectedOptionIds");
            if(answer.isMissingNode() || answer.isEmpty()) skipped++;
            else if(ids(answer).equals(ids(q.path("correctOptionIds")))) correct++;
            points=points.add(questionPoints(q,answer,partial));
        }
        int total=questions.size();
        // Do not round individual fractions before summing. Legacy policy retains its historical precision.
        double percent=points.multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total),partial?1:2,RoundingMode.HALF_UP).doubleValue();
        return new Score(total,correct,total-correct-skipped,skipped,percent,points.doubleValue());
    }
    static BigDecimal questionPoints(JsonNode question,JsonNode selection,boolean partial) {
        var selected=ids(selection);
        var correct=ids(question.path("correctOptionIds"));
        if(selected.isEmpty() || correct.isEmpty()) return BigDecimal.ZERO;
        if(selected.equals(correct)) return BigDecimal.ONE;
        if(!partial || !question.path("type").asText().equalsIgnoreCase("multiple_choice")
                || !correct.containsAll(selected)) return BigDecimal.ZERO;
        return BigDecimal.valueOf(selected.size()).divide(BigDecimal.valueOf(correct.size()),MathContext.DECIMAL128);
    }
    static Set<String> ids(JsonNode values) {
        var ids=new HashSet<String>(); for(var value:values) ids.add(value.asText());return ids;
    }
}
