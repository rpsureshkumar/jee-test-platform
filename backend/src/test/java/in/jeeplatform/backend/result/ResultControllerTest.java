package in.jeeplatform.backend.result;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import in.jeeplatform.backend.PostgresTestConfiguration;
import in.jeeplatform.backend.attempt.AttemptService;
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

@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ResultControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String OWNER_EMAIL = "owner@result.test";
    private static final String OTHER_EMAIL = "other@result.test";
    private static final String QUESTION_PREFIX = "result-test-";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private AttemptService attemptService;

    private long ownerId;
    private long testId;
    private long attemptId;

    @BeforeEach
    void prepare() {
        clean();
        ownerId = createStudent(OWNER_EMAIL);
        createStudent(OTHER_EMAIL);
        testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Result mock', 180, ?) returning id
                """, Long.class, ownerId);
        long sectionId = jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, 'Physics', 'Single correct', 1, '{"correct":4,"wrong":-1,"unattempted":0}'::jsonb)
                returning id
                """, Long.class, testId);
        long rightQuestion = insertQuestion("q1", sectionId, 1);
        long wrongQuestion = insertQuestion("q2", sectionId, 2);
        insertQuestion("q3", sectionId, 3);
        attemptId = jdbc.queryForObject("""
                insert into attempts (student_id, test_id, ends_at) values (?, ?, now() + interval '3 hours')
                returning id
                """, Long.class, ownerId, testId);
        saveAnswer(rightQuestion, "{\"selected\":[\"A\"]}", 40);
        saveAnswer(wrongQuestion, "{\"selected\":[\"B\"]}", 20);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts");
        jdbc.update("delete from live_tests");
        jdbc.update("delete from tests where title = 'Result mock'");
        jdbc.update("delete from questions where question_id like ?", QUESTION_PREFIX + "%");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from consents where student_id in (select id from accounts where email in (?, ?))",
                OWNER_EMAIL, OTHER_EMAIL);
        jdbc.update("delete from accounts where email in (?, ?)", OWNER_EMAIL, OTHER_EMAIL);
    }

    @Test
    void aSubmittedAttemptListsEveryQuestionWithMarksAndSolution() throws Exception {
        attemptService.submit(ownerId, attemptId);

        mockMvc.perform(get("/api/attempts/{id}/result", attemptId).session(signIn(OWNER_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marks").value(3))
                .andExpect(jsonPath("$.total.correct").value(1))
                .andExpect(jsonPath("$.total.wrong").value(1))
                .andExpect(jsonPath("$.total.unattempted").value(1))
                .andExpect(jsonPath("$.total.accuracy").value(50.0))
                .andExpect(jsonPath("$.total.timeSpentSeconds").value(60))
                .andExpect(jsonPath("$.subjects", hasSize(1)))
                .andExpect(jsonPath("$.subjects[0].subject").value("Physics"))
                .andExpect(jsonPath("$.subjects[0].sections[0].name").value("Single correct"))
                .andExpect(jsonPath("$.questions", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].marks").value(4))
                .andExpect(jsonPath("$.questions[0].myResponse.selected[0]").value("A"))
                .andExpect(jsonPath("$.questions[0].correctAnswer.accepted[0][0]").value("A"))
                .andExpect(jsonPath("$.questions[0].solution").value("Solution of q1"))
                .andExpect(jsonPath("$.questions[1].marks").value(-1))
                .andExpect(jsonPath("$.questions[2].outcome").value("UNATTEMPTED"))
                .andExpect(jsonPath("$.questions[2].myResponse").doesNotExist())
                .andExpect(jsonPath("$.questions[2].solution").value("Solution of q3"));
    }

    @Test
    void anotherStudentsAttemptReturns404ResultNotFound() throws Exception {
        attemptService.submit(ownerId, attemptId);

        mockMvc.perform(get("/api/attempts/{id}/result", attemptId).session(signIn(OTHER_EMAIL)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Result not found"));
    }

    @Test
    void anUnknownAttemptReturns404ResultNotFound() throws Exception {
        mockMvc.perform(get("/api/attempts/{id}/result", 987654).session(signIn(OWNER_EMAIL)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Result not found"));
    }

    @Test
    void anAttemptThatIsNotSubmittedReturns409() throws Exception {
        mockMvc.perform(get("/api/attempts/{id}/result", attemptId).session(signIn(OWNER_EMAIL)))
                .andExpect(status().isConflict());
    }

    @Test
    void aLiveTestResultIsHeldUntilTheLiveTestEnds() throws Exception {
        long liveTestId = scheduleLiveTest();
        jdbc.update("update attempts set live_test_id = ? where id = ?", liveTestId, attemptId);
        attemptService.submit(ownerId, attemptId);
        MockHttpSession session = signIn(OWNER_EMAIL);

        mockMvc.perform(get("/api/attempts/{id}/result", attemptId).session(session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The result will be shown when the live test ends"));

        jdbc.update("update live_tests set starts_at = now() - interval '4 hours', "
                + "ends_at = now() - interval '1 minute'");
        mockMvc.perform(get("/api/attempts/{id}/result", attemptId).session(session))
                .andExpect(status().isOk());
    }

    @Test
    void withoutASessionTheRequestIsRefused() throws Exception {
        mockMvc.perform(get("/api/attempts/{id}/result", attemptId)).andExpect(status().isUnauthorized());
    }

    private long scheduleLiveTest() {
        Instant startsAt = Instant.now().minus(1, ChronoUnit.HOURS);
        Instant endsAt = Instant.now().plus(2, ChronoUnit.HOURS);
        return jdbc.queryForObject("""
                insert into live_tests (test_id, title, starts_at, ends_at, created_by)
                values (?, 'Live mock', ?, ?, ?) returning id
                """, Long.class, testId, Timestamp.from(startsAt), Timestamp.from(endsAt), ownerId);
    }

    private long createStudent(String email) {
        long id = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', ?, ?, 'Student') returning id
                """, Long.class, email, new BCryptPasswordEncoder().encode(PASSWORD));
        jdbc.update("insert into students (account_id, target_exam, target_year, parent_name, parent_email) "
                + "values (?, 'MAIN', 2027, 'Parent', 'parent@example.com')", id);
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Parent', max(version), 'EMAIL_LINK' from consent_notices", id);
        return id;
    }

    private long insertQuestion(String name, long sectionId, int position) {
        long id = jdbc.queryForObject("""
                insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                    options, answer, solution)
                values (?, '1', 'JEE Main', 'Physics', 'units', 'si', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"a"},{"key":"B","text":"b"}]'::jsonb,
                    '{"accepted":[["A"]]}'::jsonb, ?) returning id
                """, Long.class, QUESTION_PREFIX + name, "Solution of " + name);
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, ?, ?)",
                sectionId, position, id);
        return id;
    }

    private void saveAnswer(long questionId, String response, int seconds) {
        jdbc.update("""
                insert into attempt_answers (attempt_id, question_id, response, state, time_spent_seconds)
                values (?, ?, ?::jsonb, 'ANSWERED', ?)
                """, attemptId, questionId, response, seconds);
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }
}
