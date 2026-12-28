package in.jeeplatform.backend.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class QuestionScorerTest {

    private static final String SINGLE_SCHEME = "{\"correct\":4,\"wrong\":-1,\"unattempted\":0}";
    // The 2024 JEE Advanced multiple-correct scheme as the paper reader stores it.
    private static final String MULTIPLE_SCHEME = """
            {"correct":4,"wrong":-2,"unattempted":0,"partial":[
              {"correct_options":[4],"chosen_correct":3,"marks":3},
              {"correct_options":[3,4],"chosen_correct":2,"marks":2},
              {"correct_options":[2,3,4],"chosen_correct":1,"marks":1}]}
            """;
    private static final String NUMERICAL_SCHEME = "{\"correct\":3,\"wrong\":0,\"unattempted\":0}";

    private final ObjectMapper mapper = new ObjectMapper();
    private final QuestionScorer scorer = new QuestionScorer();

    private QuestionScore score(String type, String scheme, String answer, String response) {
        return scorer.score(type, json(scheme), json(answer), response == null ? null : json(response));
    }

    private JsonNode json(String text) {
        return mapper.readTree(text);
    }

    private static final String KEY_A_C = "{\"accepted\":[[\"A\",\"C\"]]}";

    @Test
    void multipleCorrectWithOnlySomeCorrectOptionsGetsThePartialMarksOfTheScheme() {
        QuestionScore result = score("multiple", MULTIPLE_SCHEME, KEY_A_C, "{\"selected\":[\"A\"]}");

        assertThat(result.outcome()).isEqualTo(ScoreOutcome.PARTIAL);
        assertThat(result.marks()).isEqualByComparingTo("1");
    }

    @Test
    void partialMarksDependOnHowManyCorrectOptionsTheKeyHas() {
        String keyOfFour = "{\"accepted\":[[\"A\",\"B\",\"C\",\"D\"]]}";

        assertThat(score("multiple", MULTIPLE_SCHEME, keyOfFour, "{\"selected\":[\"A\",\"B\",\"C\"]}").marks())
                .isEqualByComparingTo("3");
        assertThat(score("multiple", MULTIPLE_SCHEME, keyOfFour, "{\"selected\":[\"A\",\"B\"]}").marks())
                .isEqualByComparingTo("2");
    }

    @Test
    void multipleCorrectWithAWrongOptionGetsTheNegativeMark() {
        QuestionScore result = score("multiple", MULTIPLE_SCHEME, KEY_A_C, "{\"selected\":[\"A\",\"B\"]}");

        assertThat(result.outcome()).isEqualTo(ScoreOutcome.WRONG);
        assertThat(result.marks()).isEqualByComparingTo("-2");
    }

    @Test
    void multipleCorrectWithAllCorrectOptionsGetsFullMarksInAnyOrder() {
        QuestionScore result = score("multiple", MULTIPLE_SCHEME, KEY_A_C, "{\"selected\":[\"C\",\"A\"]}");

        assertThat(result.outcome()).isEqualTo(ScoreOutcome.CORRECT);
        assertThat(result.marks()).isEqualByComparingTo("4");
    }

    @Test
    void aSubsetNoPartialRuleNamesEarnsNothingAndIsNotNegative() {
        String keyOfTwo = "{\"accepted\":[[\"A\",\"B\"]]}";
        String schemeWithoutRuleForTwo = "{\"correct\":4,\"wrong\":-2,\"unattempted\":0,\"partial\":[]}";

        QuestionScore result = score("multiple", schemeWithoutRuleForTwo, keyOfTwo, "{\"selected\":[\"A\"]}");

        assertThat(result.marks()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void anUnansweredQuestionGivesTheUnattemptedMarksOfTheScheme() {
        assertThat(score("multiple", MULTIPLE_SCHEME, KEY_A_C, null).marks()).isEqualByComparingTo("0");
        assertThat(score("single", SINGLE_SCHEME, "{\"accepted\":[[\"B\"]]}", null).outcome())
                .isEqualTo(ScoreOutcome.UNATTEMPTED);
        assertThat(score("numerical", NUMERICAL_SCHEME, "{\"accepted\":[2]}", "{\"value\":\" \"}").outcome())
                .isEqualTo(ScoreOutcome.UNATTEMPTED);
    }

    @Test
    void singleCorrectGivesFullMarksWhenRightAndTheNegativeMarkWhenWrong() {
        String key = "{\"accepted\":[[\"B\"]]}";

        assertThat(score("single", SINGLE_SCHEME, key, "{\"selected\":[\"B\"]}").marks()).isEqualByComparingTo("4");
        QuestionScore wrong = score("single", SINGLE_SCHEME, key, "{\"selected\":[\"C\"]}");
        assertThat(wrong.outcome()).isEqualTo(ScoreOutcome.WRONG);
        assertThat(wrong.marks()).isEqualByComparingTo("-1");
    }

    @Test
    void singleCorrectNeverGetsPartialMarks() {
        QuestionScore result = score("single", MULTIPLE_SCHEME, "{\"accepted\":[[\"A\"],[\"B\"]]}",
                "{\"selected\":[\"A\",\"B\"]}");

        assertThat(result.outcome()).isEqualTo(ScoreOutcome.WRONG);
    }

    @Test
    void numericalAnswersAreComparedAsNumbersNotText() {
        String key = "{\"accepted\":[2.5]}";

        assertThat(score("numerical", NUMERICAL_SCHEME, key, "{\"value\":\"2.50\"}").outcome())
                .isEqualTo(ScoreOutcome.CORRECT);
        assertThat(score("numerical", NUMERICAL_SCHEME, key, "{\"value\":\"2.6\"}").outcome())
                .isEqualTo(ScoreOutcome.WRONG);
    }

    @Test
    void numericalAnswerInsideTheKeyRangeIsCorrectIncludingTheBounds() {
        String key = "{\"accepted\":[],\"range\":{\"min\":26,\"max\":33}}";

        assertThat(score("numerical", NUMERICAL_SCHEME, key, "{\"value\":\"26\"}").outcome())
                .isEqualTo(ScoreOutcome.CORRECT);
        assertThat(score("numerical", NUMERICAL_SCHEME, key, "{\"value\":\"33.0\"}").outcome())
                .isEqualTo(ScoreOutcome.CORRECT);
        assertThat(score("numerical", NUMERICAL_SCHEME, key, "{\"value\":\"33.1\"}").outcome())
                .isEqualTo(ScoreOutcome.WRONG);
    }

    @Test
    void aBonusQuestionGivesFullMarksToEveryoneEvenWhenUnanswered() {
        String key = "{\"accepted\":[[\"A\"]],\"status\":\"bonus\"}";

        assertThat(score("single", SINGLE_SCHEME, key, null).marks()).isEqualByComparingTo("4");
        assertThat(score("single", SINGLE_SCHEME, key, "{\"selected\":[\"D\"]}").marks()).isEqualByComparingTo("4");
    }

    @Test
    void aBonusForAttemptedQuestionsGivesNothingToThoseWhoLeftItBlank() {
        String key = "{\"accepted\":[[\"A\"]],\"status\":\"bonus_if_attempted\"}";

        assertThat(score("single", SINGLE_SCHEME, key, "{\"selected\":[\"D\"]}").marks()).isEqualByComparingTo("4");
        assertThat(score("single", SINGLE_SCHEME, key, null).marks()).isEqualByComparingTo("0");
    }
}
