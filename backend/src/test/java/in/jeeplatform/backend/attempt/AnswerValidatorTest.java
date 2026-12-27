package in.jeeplatform.backend.attempt;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class AnswerValidatorTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final JsonNode OPTIONS = JSON.readTree(
            "[{\"key\":\"A\"},{\"key\":\"B\"},{\"key\":\"C\"},{\"key\":\"D\"}]");

    private final AnswerValidator validator = new AnswerValidator();

    @Test
    void aSingleChoiceWithAKnownOptionIsAccepted() {
        assertDoesNotThrow(() -> validator.validate("single", OPTIONS, "ANSWERED", json("{\"selected\":[\"B\"]}")));
    }

    @Test
    void anOptionThatDoesNotExistIsRejected() {
        assertInvalid("single", "ANSWERED", "{\"selected\":[\"E\"]}");
    }

    @Test
    void aSingleChoiceWithTwoOptionsIsRejected() {
        assertInvalid("single", "ANSWERED", "{\"selected\":[\"A\",\"B\"]}");
    }

    @Test
    void aMultipleChoiceAcceptsSeveralDistinctOptionsButNotRepeats() {
        assertDoesNotThrow(() -> validator.validate("multiple", OPTIONS, "ANSWERED_MARKED",
                json("{\"selected\":[\"A\",\"C\"]}")));
        assertInvalid("multiple", "ANSWERED", "{\"selected\":[\"A\",\"A\"]}");
    }

    @Test
    void aNumericalAnswerMustLookLikeANumber() {
        assertDoesNotThrow(() -> validator.validate("numerical", null, "ANSWERED", json("{\"value\":\"-12.5\"}")));
        assertInvalid("numerical", "ANSWERED", "{\"value\":\"12abc\"}");
        assertInvalid("numerical", "ANSWERED", "{\"value\":\"1e5\"}");
        assertInvalid("numerical", "ANSWERED", "{\"selected\":[\"A\"]}");
    }

    @Test
    void anAnsweredStateNeedsAResponseAndOtherStatesMustNotHaveOne() {
        assertThrows(InvalidAnswerException.class, () -> validator.validate("single", OPTIONS, "ANSWERED", null));
        assertInvalid("single", "MARKED", "{\"selected\":[\"A\"]}");
        assertDoesNotThrow(() -> validator.validate("single", OPTIONS, "MARKED", null));
    }

    private void assertInvalid(String type, String state, String response) {
        InvalidAnswerException exception = assertThrows(InvalidAnswerException.class,
                () -> validator.validate(type, OPTIONS, state, json(response)));
        org.junit.jupiter.api.Assertions.assertEquals("Invalid answer for this question", exception.getMessage());
    }

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }
}
