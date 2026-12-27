package in.jeeplatform.backend.attempt;

import tools.jackson.databind.JsonNode;

/** A question as the student sees it during a test: no answer key and no solution. */
public record AttemptQuestionResponse(long id, String questionId, String section, int position, String subject,
        String type, String stem, JsonNode options) {
}
