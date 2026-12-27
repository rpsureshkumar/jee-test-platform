package in.jeeplatform.backend.attempt;

import java.time.Instant;
import java.util.Map;

/** The result of a submit: the final status and how many questions are in each state. */
public record SubmitResponse(long attemptId, String status, Instant submittedAt, int totalQuestions,
        Map<String, Integer> counts) {
}
