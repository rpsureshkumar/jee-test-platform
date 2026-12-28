package in.jeeplatform.backend.scoring;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Judges one response with the marks stored on the question's section. Nothing about marks is fixed here:
 * the scheme comes from the paper, and the answer key from the question.
 */
@Component
public class QuestionScorer {

    private static final String BONUS_FOR_ALL = "bonus";
    private static final String BONUS_FOR_ATTEMPTED = "bonus_if_attempted";

    public QuestionScore score(String questionType, JsonNode scheme, JsonNode answer, JsonNode response) {
        boolean attempted = isAttempted(response);
        String keyStatus = answer.path("status").asString("");
        // An official bonus notice overrides the key: full marks go to everyone, or to those who attempted.
        if (keyStatus.equals(BONUS_FOR_ALL) || (keyStatus.equals(BONUS_FOR_ATTEMPTED) && attempted)) {
            return new QuestionScore(ScoreOutcome.CORRECT, marks(scheme, "correct"));
        }
        if (!attempted) {
            return new QuestionScore(ScoreOutcome.UNATTEMPTED, marks(scheme, "unattempted"));
        }
        return switch (questionType) {
            case "numerical" -> scoreNumerical(scheme, answer, response);
            case "multiple" -> scoreChoice(scheme, answer, response, true);
            default -> scoreChoice(scheme, answer, response, false);
        };
    }

    private boolean isAttempted(JsonNode response) {
        if (response == null || response.isNull()) {
            return false;
        }
        JsonNode selected = response.get("selected");
        if (selected != null) {
            return selected.isArray() && !selected.isEmpty();
        }
        return !response.path("value").asString("").isBlank();
    }

    private QuestionScore scoreChoice(JsonNode scheme, JsonNode answer, JsonNode response, boolean allowPartial) {
        Set<String> chosen = new HashSet<>();
        response.path("selected").forEach(option -> chosen.add(option.asString("")));
        BigDecimal bestPartial = null;
        for (JsonNode combination : answer.path("accepted")) {
            Set<String> correct = new HashSet<>();
            combination.forEach(option -> correct.add(option.asString("")));
            if (correct.equals(chosen)) {
                return new QuestionScore(ScoreOutcome.CORRECT, marks(scheme, "correct"));
            }
            // Any wrong option rules partial marks out for this combination.
            if (allowPartial && correct.containsAll(chosen)) {
                BigDecimal partial = partialMarks(scheme, correct.size(), chosen.size());
                bestPartial = bestPartial == null || partial.compareTo(bestPartial) > 0 ? partial : bestPartial;
            }
        }
        if (bestPartial != null) {
            return new QuestionScore(ScoreOutcome.PARTIAL, bestPartial);
        }
        return new QuestionScore(ScoreOutcome.WRONG, marks(scheme, "wrong"));
    }

    /** Marks of the rule for this many correct options and this many chosen; a subset no rule names earns 0. */
    private BigDecimal partialMarks(JsonNode scheme, int correctOptions, int chosenCorrect) {
        for (JsonNode rule : scheme.path("partial")) {
            if (rule.path("chosen_correct").asInt(-1) == chosenCorrect
                    && listsNumber(rule.path("correct_options"), correctOptions)) {
                return rule.path("marks").decimalValue();
            }
        }
        return BigDecimal.ZERO;
    }

    private boolean listsNumber(JsonNode numbers, int wanted) {
        for (JsonNode number : numbers) {
            if (number.asInt(-1) == wanted) {
                return true;
            }
        }
        return false;
    }

    private QuestionScore scoreNumerical(JsonNode scheme, JsonNode answer, JsonNode response) {
        BigDecimal value;
        try {
            value = new BigDecimal(response.path("value").asString("").trim());
        } catch (NumberFormatException notANumber) {
            return new QuestionScore(ScoreOutcome.WRONG, marks(scheme, "wrong"));
        }
        // Numbers are compared by value, so "2.50" equals 2.5.
        boolean correct = withinRange(answer.path("range"), value);
        for (JsonNode accepted : answer.path("accepted")) {
            correct = correct || accepted.decimalValue().compareTo(value) == 0;
        }
        return correct ? new QuestionScore(ScoreOutcome.CORRECT, marks(scheme, "correct"))
                : new QuestionScore(ScoreOutcome.WRONG, marks(scheme, "wrong"));
    }

    private boolean withinRange(JsonNode range, BigDecimal value) {
        return range.isObject() && range.path("min").decimalValue().compareTo(value) <= 0
                && range.path("max").decimalValue().compareTo(value) >= 0;
    }

    private BigDecimal marks(JsonNode scheme, String field) {
        return scheme.path(field).decimalValue();
    }
}
