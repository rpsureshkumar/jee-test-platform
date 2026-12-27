package in.jeeplatform.backend.attempt;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** Checks a saved response against the type and options of its question. */
@Component
class AnswerValidator {

    static final String INVALID_ANSWER_MESSAGE = "Invalid answer for this question";

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,15}(\\.\\d{1,10})?");

    void validate(String questionType, JsonNode options, String state, JsonNode response) {
        boolean answered = state.equals("ANSWERED") || state.equals("ANSWERED_MARKED");
        boolean empty = response == null || response.isNull();
        // A state that says "answered" must carry an answer, and any other state must not.
        if (answered == empty) {
            throw new InvalidAnswerException(INVALID_ANSWER_MESSAGE);
        }
        if (empty) {
            return;
        }
        boolean valid = switch (questionType) {
            case "single" -> validOptions(response, options, 1);
            case "multiple" -> validOptions(response, options, Integer.MAX_VALUE);
            case "numerical" -> validNumber(response);
            default -> false;
        };
        if (!valid) {
            throw new InvalidAnswerException(INVALID_ANSWER_MESSAGE);
        }
    }

    private boolean validOptions(JsonNode response, JsonNode options, int maxChoices) {
        JsonNode selected = response.get("selected");
        if (response.size() != 1 || selected == null || !selected.isArray() || selected.isEmpty()
                || selected.size() > maxChoices || options == null) {
            return false;
        }
        Set<String> allowed = new HashSet<>();
        options.forEach(option -> allowed.add(option.path("key").asString("")));
        Set<String> seen = new HashSet<>();
        for (JsonNode choice : selected) {
            if (!choice.isString() || !allowed.contains(choice.asString()) || !seen.add(choice.asString())) {
                return false;
            }
        }
        return true;
    }

    private boolean validNumber(JsonNode response) {
        JsonNode value = response.get("value");
        return response.size() == 1 && value != null && value.isString()
                && NUMBER.matcher(value.asString()).matches();
    }
}
