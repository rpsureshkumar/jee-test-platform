package in.jeeplatform.backend.attempt;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import in.jeeplatform.backend.PostgresTestConfiguration;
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
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class AttemptControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String EMAIL = "student@attempt.test";
    private static final String OTHER_EMAIL = "other@attempt.test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AttemptAutoSubmitJob autoSubmitJob;

    private long studentId;
    private long testId;
    private long questionRowId;

    @BeforeEach
    void prepare() {
        clean();
        studentId = createStudent(EMAIL);
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Parent', max(version), 'EMAIL_LINK' from consent_notices", studentId);
        questionRowId = jdbc.queryForObject("""
                insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                    difficulty, type, stem, options, answer, solution, status)
                values ('att-1', 'v1', 'JEE Main', 2024, 1, 1, 'Physics', 'kinematics', 'topic', 'easy', 'single',
                    'Stem', '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'SECRET-SOLUTION',
                    'approved') returning id
                """, Long.class);
        testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Paper', 180, ?) returning id
                """, Long.class, studentId);
        long sectionId = jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, 'Physics', 'Single correct', 1, '{"correct":4,"wrong":-1,"unattempted":0}'::jsonb)
                returning id
                """, Long.class, testId);
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, 1, ?)",
                sectionId, questionRowId);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts");
        jdbc.update("delete from tests");
        jdbc.update("delete from questions");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from consents where student_id in (select id from accounts where email in (?, ?))",
                EMAIL, OTHER_EMAIL);
        jdbc.update("delete from accounts where email in (?, ?)", EMAIL, OTHER_EMAIL);
    }

    @Test
    void startingA180MinutePaperSetsEndsAtOneHundredEightyMinutesAfterTheServerStart() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/tests/{id}/attempts", testId).session(signIn(EMAIL)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.questions", hasSize(1)))
                .andReturn();

        var body = objectMapper.readTree(result.getResponse().getContentAsString());
        Instant startedAt = Instant.parse(body.get("startedAt").asString());
        Instant endsAt = Instant.parse(body.get("endsAt").asString());
        assertEquals(Duration.ofMinutes(180), Duration.between(startedAt, endsAt));
        assertEquals(10_800, body.get("secondsRemaining").asLong(), 5);
    }

    @Test
    void startingAgainFromAnotherDeviceReturnsTheSameAttemptWithSavedAnswers() throws Exception {
        long attemptId = startAttempt(signIn(EMAIL));
        jdbc.update("insert into attempt_answers (attempt_id, question_id, response, state) "
                + "values (?, ?, '{\"selected\":[\"A\"]}'::jsonb, 'ANSWERED')", attemptId, questionRowId);

        mockMvc.perform(post("/api/tests/{id}/attempts", testId).session(signIn(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(attemptId))
                .andExpect(jsonPath("$.responses", hasSize(1)))
                .andExpect(jsonPath("$.responses[0].response.selected[0]").value("A"))
                .andExpect(jsonPath("$.responses[0].state").value("ANSWERED"));

        assertEquals(1, jdbc.queryForObject("select count(*) from attempts", Integer.class));
    }

    @Test
    void withoutParentConsentStartingReturns403WithTheConsentMessage() throws Exception {
        jdbc.update("delete from consents");

        mockMvc.perform(post("/api/tests/{id}/attempts", testId).session(signIn(EMAIL)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Your parent's consent is needed before your first test"));
        assertEquals(0, jdbc.queryForObject("select count(*) from attempts", Integer.class));
    }

    @Test
    void withdrawnConsentAlsoReturns403() throws Exception {
        jdbc.update("update consents set withdrawn_at = now() where withdrawn_at is null");

        mockMvc.perform(post("/api/tests/{id}/attempts", testId).session(signIn(EMAIL)))
                .andExpect(status().isForbidden());
    }

    @Test
    void theAttemptShowsQuestionsAndTimeButNoAnswersOrSolutions() throws Exception {
        long attemptId = startAttempt(signIn(EMAIL));

        mockMvc.perform(get("/api/attempts/{id}", attemptId).session(signIn(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serverNow").exists())
                .andExpect(jsonPath("$.questions[0].stem").value("Stem"))
                .andExpect(jsonPath("$.questions[0].options[0].key").value("A"))
                .andExpect(jsonPath("$.questions[0].answer").doesNotExist())
                .andExpect(jsonPath("$.questions[0].solution").doesNotExist())
                .andExpect(content().string(not(containsString("SECRET-SOLUTION"))))
                .andExpect(content().string(not(containsString("accepted"))));
    }

    @Test
    void anotherStudentCannotReadTheAttempt() throws Exception {
        long attemptId = startAttempt(signIn(EMAIL));
        createStudent(OTHER_EMAIL);

        mockMvc.perform(get("/api/attempts/{id}", attemptId).session(signIn(OTHER_EMAIL)))
                .andExpect(status().isNotFound());
    }

    @Test
    void anUnknownTestReturns404() throws Exception {
        mockMvc.perform(post("/api/tests/{id}/attempts", testId + 1000).session(signIn(EMAIL)))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutASessionTheRequestsAreRefused() throws Exception {
        mockMvc.perform(post("/api/tests/{id}/attempts", testId)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/attempts/{id}", 1)).andExpect(status().isUnauthorized());
    }

    @Test
    void aSavedAnswerComesBackOnTheAttemptWithStateAnswered() throws Exception {
        useFourOptions();
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);

        putAnswer(session, attemptId, "{\"response\":{\"selected\":[\"B\"]},\"state\":\"ANSWERED\",\"timeSpentSeconds\":20}")
                .andExpect(status().isOk());
        // Saving the same request again is harmless.
        putAnswer(session, attemptId, "{\"response\":{\"selected\":[\"B\"]},\"state\":\"ANSWERED\",\"timeSpentSeconds\":20}")
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/attempts/{id}", attemptId).session(session))
                .andExpect(jsonPath("$.responses", hasSize(1)))
                .andExpect(jsonPath("$.responses[0].questionId").value(questionRowId))
                .andExpect(jsonPath("$.responses[0].response.selected[0]").value("B"))
                .andExpect(jsonPath("$.responses[0].state").value("ANSWERED"))
                .andExpect(jsonPath("$.responses[0].timeSpentSeconds").value(20));
    }

    @Test
    void markingForReviewWithoutAnAnswerIsSaved() throws Exception {
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);

        putAnswer(session, attemptId, "{\"response\":null,\"state\":\"MARKED\",\"timeSpentSeconds\":5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("MARKED"));
    }

    @Test
    void savingAfterTheEndPlusGraceReturns409WithTheTimeIsUpMessage() throws Exception {
        useFourOptions();
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);
        jdbc.update("update attempts set started_at = now() - interval '3 hours', "
                + "ends_at = now() - interval '31 seconds' where id = ?", attemptId);

        putAnswer(session, attemptId, "{\"response\":{\"selected\":[\"A\"]},\"state\":\"ANSWERED\",\"timeSpentSeconds\":1}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Time is up. Your test has been submitted."));
        assertEquals(0, jdbc.queryForObject("select count(*) from attempt_answers", Integer.class));
    }

    @Test
    void savingAfterSubmitReturns409() throws Exception {
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);
        jdbc.update("update attempts set status = 'SUBMITTED', submitted_at = now() where id = ?", attemptId);

        putAnswer(session, attemptId, "{\"response\":null,\"state\":\"NOT_ANSWERED\",\"timeSpentSeconds\":1}")
                .andExpect(status().isConflict());
    }

    @Test
    void anOptionThatDoesNotExistReturns400WithTheInvalidAnswerMessage() throws Exception {
        useFourOptions();
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);

        putAnswer(session, attemptId, "{\"response\":{\"selected\":[\"E\"]},\"state\":\"ANSWERED\",\"timeSpentSeconds\":1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid answer for this question"));
        assertEquals(0, jdbc.queryForObject("select count(*) from attempt_answers", Integer.class));
    }

    @Test
    void anUnknownStateOrNegativeTimeReturns400() throws Exception {
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);

        putAnswer(session, attemptId, "{\"response\":null,\"state\":\"DONE\",\"timeSpentSeconds\":1}")
                .andExpect(status().isBadRequest());
        putAnswer(session, attemptId, "{\"response\":null,\"state\":\"MARKED\",\"timeSpentSeconds\":-1}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherStudentCannotSaveIntoTheAttempt() throws Exception {
        long attemptId = startAttempt(signIn(EMAIL));
        createStudent(OTHER_EMAIL);

        putAnswer(signIn(OTHER_EMAIL), attemptId, "{\"response\":null,\"state\":\"MARKED\",\"timeSpentSeconds\":1}")
                .andExpect(status().isNotFound());
    }

    @Test
    void aQuestionFromAnotherTestReturns404AndSavingWithoutASessionReturns401() throws Exception {
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);
        String body = "{\"response\":null,\"state\":\"MARKED\",\"timeSpentSeconds\":1}";

        mockMvc.perform(put("/api/attempts/{id}/answers/{questionId}", attemptId, questionRowId + 1000)
                        .session(session).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/attempts/{id}/answers/{questionId}", attemptId, questionRowId)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void submitReturnsCountsByStateAndClosesTheAttempt() throws Exception {
        useFourOptions();
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);
        putAnswer(session, attemptId, "{\"response\":{\"selected\":[\"A\"]},\"state\":\"ANSWERED\",\"timeSpentSeconds\":4}")
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.totalQuestions").value(1))
                .andExpect(jsonPath("$.counts.ANSWERED").value(1))
                .andExpect(jsonPath("$.counts.NOT_VISITED").value(0));

        putAnswer(session, attemptId, "{\"response\":null,\"state\":\"MARKED\",\"timeSpentSeconds\":1}")
                .andExpect(status().isConflict());
    }

    @Test
    void submittingAgainReturnsTheSameResultAndChangesNothing() throws Exception {
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);
        String first = mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var submittedAtBefore = jdbc.queryForObject("select submitted_at from attempts where id = ?",
                java.sql.Timestamp.class, attemptId);

        String second = mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(first, second);
        assertEquals(submittedAtBefore, jdbc.queryForObject("select submitted_at from attempts where id = ?",
                java.sql.Timestamp.class, attemptId));
    }

    @Test
    void anotherStudentCannotSubmitAndAnonymousIsRefused() throws Exception {
        long attemptId = startAttempt(signIn(EMAIL));
        createStudent(OTHER_EMAIL);

        mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(signIn(OTHER_EMAIL)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/attempts/{id}/submit", attemptId)).andExpect(status().isUnauthorized());
        assertEquals("IN_PROGRESS", jdbc.queryForObject("select status from attempts where id = ?", String.class,
                attemptId));
    }

    @Test
    void theJobAutoSubmitsAnAttemptPastItsEndWithTheSavedAnswers() throws Exception {
        useFourOptions();
        MockHttpSession session = signIn(EMAIL);
        long attemptId = startAttempt(session);
        putAnswer(session, attemptId, "{\"response\":{\"selected\":[\"B\"]},\"state\":\"ANSWERED\",\"timeSpentSeconds\":4}")
                .andExpect(status().isOk());
        jdbc.update("update attempts set started_at = now() - interval '3 hours', "
                + "ends_at = now() - interval '1 minute' where id = ?", attemptId);

        autoSubmitJob.runOnce();

        assertEquals("AUTO_SUBMITTED", jdbc.queryForObject("select status from attempts where id = ?", String.class,
                attemptId));
        assertEquals(1, jdbc.queryForObject("select count(*) from attempt_answers where attempt_id = ? "
                + "and response = '{\"selected\":[\"B\"]}'::jsonb", Integer.class, attemptId));
        mockMvc.perform(post("/api/attempts/{id}/submit", attemptId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTO_SUBMITTED"))
                .andExpect(jsonPath("$.counts.ANSWERED").value(1));
    }

    @Test
    void theJobLeavesAnAttemptThatIsStillRunning() throws Exception {
        long attemptId = startAttempt(signIn(EMAIL));

        autoSubmitJob.runOnce();

        assertEquals("IN_PROGRESS", jdbc.queryForObject("select status from attempts where id = ?", String.class,
                attemptId));
    }

    private org.springframework.test.web.servlet.ResultActions putAnswer(MockHttpSession session, long attemptId,
            String body) throws Exception {
        return mockMvc.perform(put("/api/attempts/{id}/answers/{questionId}", attemptId, questionRowId)
                .session(session).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void useFourOptions() {
        jdbc.update("update questions set options = ?::jsonb where id = ?",
                "[{\"key\":\"A\",\"text\":\"a\"},{\"key\":\"B\",\"text\":\"b\"},{\"key\":\"C\",\"text\":\"c\"},"
                        + "{\"key\":\"D\",\"text\":\"d\"}]", questionRowId);
    }

    private long startAttempt(MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/tests/{id}/attempts", testId).session(session))
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createStudent(String email) {
        long id = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', ?, ?, 'Student') returning id
                """, Long.class, email, new BCryptPasswordEncoder().encode(PASSWORD));
        jdbc.update("insert into students (account_id, target_exam, target_year, parent_name, parent_email) "
                + "values (?, 'MAIN', 2027, 'Parent', 'parent@example.com')", id);
        return id;
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }
}
