package in.jeeplatform.backend.result;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import in.jeeplatform.backend.PostgresTestConfiguration;
import in.jeeplatform.backend.scoring.RescoreService;
import in.jeeplatform.backend.scoring.RescoreSummary;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Scoring, results and progress through the HTTP API on a real database. A fixture attempt answers every
 * question type with a known outcome, so every mark below is worked out by hand from the schemes.
 */
@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ResultsJourneysIT {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String EMAIL = "student@results-journeys.test";
    private static final String KEY_PREFIX = "rj-";
    private static final String TITLE_PREFIX = "Results journeys ";

    private static final String SINGLE_SCHEME = "{\"correct\":4,\"wrong\":-1,\"unattempted\":0}";
    private static final String MULTIPLE_SCHEME = """
            {"correct":4,"wrong":-2,"unattempted":0,"partial":[
              {"correct_options":[3],"chosen_correct":2,"marks":2},
              {"correct_options":[3],"chosen_correct":1,"marks":1}]}
            """;
    private static final String NUMERICAL_SCHEME = "{\"correct\":4,\"wrong\":-1,\"unattempted\":0}";
    private static final String OPTIONS = "[{\"key\":\"A\",\"text\":\"a\"},{\"key\":\"B\",\"text\":\"b\"},"
            + "{\"key\":\"C\",\"text\":\"c\"},{\"key\":\"D\",\"text\":\"d\"}]";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private RescoreService rescoreService;

    private long studentId;
    private MockHttpSession session;
    private int questionNumber;

    @BeforeEach
    void prepare() throws Exception {
        clean();
        studentId = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', ?, ?, 'Student') returning id
                """, Long.class, EMAIL, new BCryptPasswordEncoder().encode(PASSWORD));
        jdbc.update("""
                insert into students (account_id, target_exam, target_year, parent_name, parent_email)
                values (?, 'MAIN', 2027, 'Parent', 'parent@results-journeys.test')
                """, studentId);
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Parent', max(version), 'EMAIL_LINK' from consent_notices", studentId);
        session = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }

    // Other classes share this database, so only this class's own rows are removed.
    @AfterEach
    void clean() {
        jdbc.update("delete from attempts where student_id in (select id from accounts where email = ?)", EMAIL);
        jdbc.update("delete from tests where title like ?", TITLE_PREFIX + "%");
        jdbc.update("delete from questions where question_id like ?", KEY_PREFIX + "%");
        jdbc.update("delete from consents where student_id in (select id from accounts where email = ?)", EMAIL);
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email = ?", EMAIL);
    }

    @Test
    void everyQuestionTypeOfTheFixtureAttemptScoresToItsExpectedMarks() throws Exception {
        long attemptId = submitFixtureAttempt();

        JsonNode result = result(attemptId);
        Map<String, JsonNode> byKey = questionsByKey(result);
        // Single correct: right, wrong, blank.
        assertQuestion(byKey, "rj-phy-1", "CORRECT", "4");
        assertQuestion(byKey, "rj-phy-2", "WRONG", "-1");
        assertQuestion(byKey, "rj-phy-3", "UNATTEMPTED", "0");
        // One or more correct: full, partial with two of three, a wrong option, blank.
        assertQuestion(byKey, "rj-che-1", "CORRECT", "4");
        assertQuestion(byKey, "rj-che-2", "PARTIAL", "2");
        assertQuestion(byKey, "rj-che-3", "WRONG", "-2");
        assertQuestion(byKey, "rj-che-4", "UNATTEMPTED", "0");
        // Numerical: 2.50 equals the key 2.5, a wrong number, a value inside the range, a bonus left blank.
        assertQuestion(byKey, "rj-mat-1", "CORRECT", "4");
        assertQuestion(byKey, "rj-mat-2", "WRONG", "-1");
        assertQuestion(byKey, "rj-mat-3", "CORRECT", "4");
        assertQuestion(byKey, "rj-mat-4", "CORRECT", "4");

        assertThat(result.get("marks").decimalValue()).isEqualByComparingTo("18");
        assertThat(subjectMarks(result)).containsEntry("Physics", "3").containsEntry("Chemistry", "4")
                .containsEntry("Mathematics", "11");
        JsonNode total = result.get("total");
        assertThat(total.get("questionCount").asInt()).isEqualTo(11);
        assertThat(total.get("correct").asInt()).isEqualTo(5);
        assertThat(total.get("wrong").asInt()).isEqualTo(3);
        assertThat(total.get("partial").asInt()).isEqualTo(1);
        assertThat(total.get("unattempted").asInt()).isEqualTo(2);
    }

    @Test
    void submittingThenOpeningTheResultShowsTheTotalAndABeforeSubmitRequestIsRefused() throws Exception {
        long testId = buildFixtureTest();
        long attemptId = startAttempt(testId);
        saveAnswer(attemptId, rowId("rj-phy-1"), "{\"selected\":[\"A\"]}");

        mockMvc.perform(get("/api/attempts/{id}/result", attemptId).session(session))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(session)).andExpect(status().isOk());

        JsonNode result = result(attemptId);
        assertThat(result.get("status").asString()).isEqualTo("SUBMITTED");
        assertThat(result.get("testTitle").asString()).isEqualTo(TITLE_PREFIX + "fixture");
        // 4 for rj-phy-1 and 4 for the bonus rj-mat-4, which scores for everyone; the rest are blank.
        assertThat(result.get("marks").decimalValue()).isEqualByComparingTo("8");
    }

    @Test
    void progressAfterThreeTestsListsThemInOrderWithMarksPercentagesAndTheWeakChapter() throws Exception {
        // Each paper has two Physics questions on one chapter: both right, one right, both wrong.
        long first = submitTwoQuestionPaper("one", "A", "A");
        long second = submitTwoQuestionPaper("two", "A", "B");
        long third = submitTwoQuestionPaper("three", "B", "B");

        JsonNode progress = objectMapper.readTree(mockMvc.perform(get("/api/students/me/progress").session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        JsonNode points = progress.get("scorePoints");
        assertThat(points).hasSize(3);
        assertThat(points.get(0).get("attemptId").asLong()).isEqualTo(first);
        assertThat(points.get(1).get("attemptId").asLong()).isEqualTo(second);
        assertThat(points.get(2).get("attemptId").asLong()).isEqualTo(third);
        assertThat(points.get(0).get("marks").decimalValue()).isEqualByComparingTo("8");
        assertThat(points.get(1).get("marks").decimalValue()).isEqualByComparingTo("3");
        assertThat(points.get(2).get("marks").decimalValue()).isEqualByComparingTo("-2");
        assertThat(points.get(0).get("percentage").decimalValue()).isEqualByComparingTo("100");
        assertThat(points.get(1).get("percentage").decimalValue()).isEqualByComparingTo("37.5");
        assertThat(points.get(2).get("percentage").decimalValue()).isEqualByComparingTo("-25");
        assertThat(progress.get("attemptsConsidered").asInt()).isEqualTo(3);
        JsonNode weak = progress.get("weakChapters");
        assertThat(weak).hasSize(1);
        assertThat(weak.get(0).get("chapter").asString()).isEqualTo("kinematics");
        assertThat(weak.get(0).get("accuracyPercentage").decimalValue()).isEqualByComparingTo("50");
    }

    @Test
    void afterAKeyChangeReScoringMakesTheResultPageAndProgressShowTheNewTotal() throws Exception {
        long attemptId = submitFixtureAttempt();
        assertThat(result(attemptId).get("marks").decimalValue()).isEqualByComparingTo("18");
        // The student answered B on rj-phy-2; the corrected key accepts B instead of A.
        jdbc.update("update questions set imported_at = now() - interval '1 day' where question_id like ?",
                KEY_PREFIX + "%");
        insertQuestion("rj-phy-2", "2", "Physics", "kinematics", "single", "{\"accepted\":[[\"B\"]]}");

        RescoreSummary summary = rescoreService.rescore(Map.of("rj-phy-2", "Official key correction"));

        assertThat(summary.rescored()).isEqualTo(1);
        assertThat(summary.failed()).isZero();
        JsonNode result = result(attemptId);
        assertThat(result.get("marks").decimalValue()).isEqualByComparingTo("23");
        assertQuestion(questionsByKey(result), "rj-phy-2", "CORRECT", "4");
        assertThat(subjectMarks(result)).containsEntry("Physics", "8");
        JsonNode progress = objectMapper.readTree(mockMvc.perform(get("/api/students/me/progress").session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(progress.get("scorePoints").get(0).get("marks").decimalValue()).isEqualByComparingTo("23");
    }

    private long submitFixtureAttempt() throws Exception {
        long attemptId = startAttempt(buildFixtureTest());
        saveAnswer(attemptId, rowId("rj-phy-1"), "{\"selected\":[\"A\"]}");
        saveAnswer(attemptId, rowId("rj-phy-2"), "{\"selected\":[\"B\"]}");
        saveAnswer(attemptId, rowId("rj-che-1"), "{\"selected\":[\"A\",\"B\",\"C\"]}");
        saveAnswer(attemptId, rowId("rj-che-2"), "{\"selected\":[\"A\",\"B\"]}");
        saveAnswer(attemptId, rowId("rj-che-3"), "{\"selected\":[\"A\",\"D\"]}");
        saveAnswer(attemptId, rowId("rj-mat-1"), "{\"value\":\"2.50\"}");
        saveAnswer(attemptId, rowId("rj-mat-2"), "{\"value\":\"7\"}");
        saveAnswer(attemptId, rowId("rj-mat-3"), "{\"value\":\"10.05\"}");
        mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(session)).andExpect(status().isOk());
        return attemptId;
    }

    /** Three sections, one per question type; rj-mat-4 is a bonus, so it scores even though it is blank. */
    private long buildFixtureTest() {
        long testId = insertTest(TITLE_PREFIX + "fixture");
        long physics = insertSection(testId, "Physics", "Single correct", 1, SINGLE_SCHEME);
        long chemistry = insertSection(testId, "Chemistry", "One or more correct", 2, MULTIPLE_SCHEME);
        long maths = insertSection(testId, "Mathematics", "Numerical", 3, NUMERICAL_SCHEME);
        place(physics, 1, insertQuestion("rj-phy-1", "1", "Physics", "kinematics", "single",
                "{\"accepted\":[[\"A\"]]}"));
        place(physics, 2, insertQuestion("rj-phy-2", "1", "Physics", "kinematics", "single",
                "{\"accepted\":[[\"A\"]]}"));
        place(physics, 3, insertQuestion("rj-phy-3", "1", "Physics", "kinematics", "single",
                "{\"accepted\":[[\"A\"]]}"));
        for (int index = 1; index <= 4; index++) {
            place(chemistry, index, insertQuestion("rj-che-" + index, "1", "Chemistry", "atomic-structure",
                    "multiple", "{\"accepted\":[[\"A\",\"B\",\"C\"]]}"));
        }
        place(maths, 1, insertQuestion("rj-mat-1", "1", "Mathematics", "logarithms", "numerical",
                "{\"accepted\":[2.5]}"));
        place(maths, 2, insertQuestion("rj-mat-2", "1", "Mathematics", "logarithms", "numerical",
                "{\"accepted\":[3]}"));
        place(maths, 3, insertQuestion("rj-mat-3", "1", "Mathematics", "logarithms", "numerical",
                "{\"accepted\":[],\"range\":{\"min\":9.9,\"max\":10.1}}"));
        place(maths, 4, insertQuestion("rj-mat-4", "1", "Mathematics", "logarithms", "numerical",
                "{\"accepted\":[1],\"status\":\"bonus\"}"));
        return testId;
    }

    private long submitTwoQuestionPaper(String name, String firstAnswer, String secondAnswer) throws Exception {
        long testId = insertTest(TITLE_PREFIX + name);
        long section = insertSection(testId, "Physics", "Single correct", 1, SINGLE_SCHEME);
        long firstRow = insertQuestion("rj-" + name + "-1", "1", "Physics", "kinematics", "single",
                "{\"accepted\":[[\"A\"]]}");
        long secondRow = insertQuestion("rj-" + name + "-2", "1", "Physics", "kinematics", "single",
                "{\"accepted\":[[\"A\"]]}");
        place(section, 1, firstRow);
        place(section, 2, secondRow);
        long attemptId = startAttempt(testId);
        saveAnswer(attemptId, firstRow, "{\"selected\":[\"" + firstAnswer + "\"]}");
        saveAnswer(attemptId, secondRow, "{\"selected\":[\"" + secondAnswer + "\"]}");
        mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(session)).andExpect(status().isOk());
        return attemptId;
    }

    private long insertTest(String title) {
        return jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', ?, 180, ?) returning id
                """, Long.class, title, studentId);
    }

    private long insertSection(long testId, String subject, String name, int position, String scheme) {
        return jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, ?, ?, ?, ?::jsonb) returning id
                """, Long.class, testId, subject, name, position, scheme);
    }

    private long insertQuestion(String key, String version, String subject, String chapter, String type,
            String answer) {
        questionNumber++;
        return jdbc.queryForObject("""
                insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                    difficulty, type, stem, options, answer, solution, status)
                values (?, ?, 'JEE Main', 2090, 1, ?, ?, ?, 'topic', 'easy', ?, 'Stem', ?::jsonb, ?::jsonb,
                    'Solution', 'approved') returning id
                """, Long.class, key, version, questionNumber, subject, chapter, type, OPTIONS, answer);
    }

    private void place(long sectionId, int position, long questionRow) {
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, ?, ?)",
                sectionId, position, questionRow);
    }

    private long rowId(String key) {
        return jdbc.queryForObject("select id from questions where question_id = ?", Long.class, key);
    }

    private long startAttempt(long testId) throws Exception {
        String body = mockMvc.perform(post("/api/tests/{id}/attempts", testId).session(session))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void saveAnswer(long attemptId, long questionRow, String response) throws Exception {
        mockMvc.perform(put("/api/attempts/{a}/answers/{q}", attemptId, questionRow).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"response\":" + response + ",\"state\":\"ANSWERED\",\"timeSpentSeconds\":30}"))
                .andExpect(status().isOk());
    }

    private JsonNode result(long attemptId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/attempts/{id}/result", attemptId).session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private Map<String, JsonNode> questionsByKey(JsonNode result) {
        Map<String, JsonNode> byKey = new HashMap<>();
        result.get("questions").forEach(question -> byKey.put(question.get("questionKey").asString(), question));
        return byKey;
    }

    private Map<String, String> subjectMarks(JsonNode result) {
        Map<String, String> marks = new HashMap<>();
        result.get("subjects").forEach(subject -> marks.put(subject.get("subject").asString(),
                subject.get("marks").decimalValue().stripTrailingZeros().toPlainString()));
        return marks;
    }

    private void assertQuestion(Map<String, JsonNode> byKey, String key, String outcome, String marks) {
        JsonNode question = byKey.get(key);
        assertThat(question).as(key).isNotNull();
        assertThat(question.get("outcome").asString()).as(key + " outcome").isEqualTo(outcome);
        assertThat(question.get("marks").decimalValue()).as(key + " marks").isEqualByComparingTo(marks);
    }
}
