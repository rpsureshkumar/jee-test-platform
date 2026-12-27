package in.jeeplatform.backend.attempt;

import java.time.Instant;

import tools.jackson.databind.JsonNode;

public record SavedResponse(long questionId, JsonNode response, String state, int timeSpentSeconds,
        Instant savedAt) {
}
