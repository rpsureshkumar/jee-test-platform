package in.jeeplatform.backend.attempt;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import tools.jackson.databind.JsonNode;

/**
 * One saved answer. response is {"selected": ["A"]} or {"value": "12.5"}, or null when the student clears it.
 */
public record AnswerRequest(
        JsonNode response,
        @NotNull(message = "State is required")
        @Pattern(regexp = "NOT_VISITED|NOT_ANSWERED|ANSWERED|MARKED|ANSWERED_MARKED",
                message = "State must be NOT_VISITED, NOT_ANSWERED, ANSWERED, MARKED or ANSWERED_MARKED")
        String state,
        @NotNull(message = "Time spent is required")
        @Min(value = 0, message = "Time spent cannot be negative")
        @Max(value = 86_400, message = "Time spent is too large")
        Integer timeSpentSeconds) {
}
