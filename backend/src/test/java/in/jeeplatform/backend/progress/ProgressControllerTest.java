package in.jeeplatform.backend.progress;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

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

@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ProgressControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String STUDENT_EMAIL = "progress-student@tests.test";
    private static final String OTHER_EMAIL = "progress-other@tests.test";
    private static final String ADMIN_EMAIL = "progress-admin@tests.test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long studentId;
    private long otherStudentId;

    @BeforeEach
    void setUp() {
        clean();
        String hash = new BCryptPasswordEncoder().encode(PASSWORD);
        long adminId = insertAccount("ADMIN", ADMIN_EMAIL, hash);
        studentId = insertStudent(STUDENT_EMAIL, hash);
        otherStudentId = insertStudent(OTHER_EMAIL, hash);
        long testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Progress mock', 180, ?) returning id
                """, Long.class, adminId);
        long sectionId = jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, 'Physics', 'Physics A', 1, '{"correct":4,"wrong":-1,"unattempted":0}'::jsonb)
                returning id
                """, Long.class, testId);
        List<Long> kinematics = insertQuestions(sectionId, "Kinematics", 5, 1);
        List<Long> optics = insertQuestions(sectionId, "Optics", 3, 6);
        // Kinematics: 1 of 5 correct in each of 3 attempts, 15 seen. Optics: all wrong, but opened in the latest
        // attempt only, so 3 seen; the other attempts leave Optics unvisited.
        for (int day = 3; day >= 1; day--) {
            submitAttempt(testId, day, kinematics, optics, day == 1);
        }
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts where student_id in (select id from accounts where email in (?, ?))",
                STUDENT_EMAIL, OTHER_EMAIL);
        jdbc.update("delete from tests where title = 'Progress mock'");
        jdbc.update("delete from questions where question_id like 'progress-test-%'");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email in (?, ?, ?)", STUDENT_EMAIL, OTHER_EMAIL, ADMIN_EMAIL);
    }

    @Test
    void threeSubmittedTestsGiveThreePointsInDateOrder() throws Exception {
        mockMvc.perform(get("/api/students/me/progress").session(signIn(STUDENT_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scorePoints", hasSize(3)))
                .andExpect(jsonPath("$.scorePoints[0].marks").value(1.0))
                .andExpect(jsonPath("$.scorePoints[0].maxMarks").value(32.0))
                .andExpect(jsonPath("$.scorePoints[0].percentage").value(3.13))
                .andExpect(jsonPath("$.scorePoints[0].subjects[0].subject").value("Physics"));
    }

    @Test
    void pointsAreOrderedBySubmissionTimeNotByAttemptId() throws Exception {
        String body = mockMvc.perform(get("/api/students/me/progress").session(signIn(STUDENT_EMAIL)))
                .andReturn().getResponse().getContentAsString();
        List<String> submittedAt = new ArrayList<>();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\"submittedAt\":\"([^\"]+)\"")
                .matcher(body);
        while (matcher.find()) {
            submittedAt.add(matcher.group(1));
        }
        org.assertj.core.api.Assertions.assertThat(submittedAt).hasSize(3).isSorted();
    }

    @Test
    void aChapterWithOnlyThreeQuestionsSeenIsNotListedAsWeak() throws Exception {
        mockMvc.perform(get("/api/students/me/progress").session(signIn(STUDENT_EMAIL)))
                .andExpect(jsonPath("$.weakChapters", hasSize(1)))
                .andExpect(jsonPath("$.weakChapters[0].chapter").value("Kinematics"))
                .andExpect(jsonPath("$.weakChapters[0].questionsSeen").value(15))
                .andExpect(jsonPath("$.weakChapters[0].accuracyPercentage").value(20.0))
                .andExpect(jsonPath("$.attemptsConsidered").value(3));
    }

    @Test
    void anAdminReadsTheProgressOfAnyStudent() throws Exception {
        mockMvc.perform(get("/api/admin/students/" + studentId + "/progress").session(signIn(ADMIN_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value(studentId))
                .andExpect(jsonPath("$.scorePoints", hasSize(3)));
    }

    @Test
    void aStudentWithNoSubmittedTestsGetsEmptyLists() throws Exception {
        mockMvc.perform(get("/api/admin/students/" + otherStudentId + "/progress").session(signIn(ADMIN_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scorePoints", hasSize(0)))
                .andExpect(jsonPath("$.weakChapters", hasSize(0)));
    }

    @Test
    void anUnknownStudentIsNotFound() throws Exception {
        mockMvc.perform(get("/api/admin/students/999999999/progress").session(signIn(ADMIN_EMAIL)))
                .andExpect(status().isNotFound());
    }

    @Test
    void aStudentCannotUseTheAdminPath() throws Exception {
        mockMvc.perform(get("/api/admin/students/" + otherStudentId + "/progress").session(signIn(STUDENT_EMAIL)))
                .andExpect(status().isForbidden());
    }

    @Test
    void withoutASessionProgressIsRefused() throws Exception {
        mockMvc.perform(get("/api/students/me/progress"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    private long insertAccount(String role, String email, String hash) {
        return jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name) values (?, ?, ?, 'Name') returning id
                """, Long.class, role, email, hash);
    }

    private long insertStudent(String email, String hash) {
        long id = insertAccount("STUDENT", email, hash);
        jdbc.update("""
                insert into students (account_id, target_exam, target_year, parent_name, parent_email)
                values (?, 'MAIN', 2027, 'Parent', ?)
                """, id, "parent-" + email);
        return id;
    }

    private List<Long> insertQuestions(long sectionId, String chapter, int count, int firstPosition) {
        List<Long> ids = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            long id = jdbc.queryForObject("""
                    insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                        options, answer, solution)
                    values (?, 'v1', 'JEE Main', 'Physics', ?, 't', 'easy', 'single', 'Stem',
                        '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution') returning id
                    """, Long.class, "progress-test-" + chapter + "-" + index, chapter);
            jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, ?, ?)",
                    sectionId, firstPosition + index, id);
            ids.add(id);
        }
        return ids;
    }

    /** The first Kinematics question is right and every other opened question is wrong. */
    private void submitAttempt(long testId, int daysAgo, List<Long> kinematics, List<Long> optics,
            boolean opticsVisited) {
        long attemptId = jdbc.queryForObject("""
                insert into attempts (student_id, test_id, started_at, ends_at, status, submitted_at)
                values (?, ?, now() - make_interval(days => ?) - interval '3 hours',
                        now() - make_interval(days => ?), 'SUBMITTED', now() - make_interval(days => ?) - interval '1 hour')
                returning id
                """, Long.class, studentId, testId, daysAgo, daysAgo, daysAgo);
        List<Long> all = new ArrayList<>(kinematics);
        all.addAll(optics);
        for (long questionId : all) {
            boolean visited = opticsVisited || !optics.contains(questionId);
            boolean correct = questionId == kinematics.get(0);
            String outcome = !visited ? "UNATTEMPTED" : correct ? "CORRECT" : "WRONG";
            jdbc.update("insert into attempt_answers (attempt_id, question_id, state) values (?, ?, ?)",
                    attemptId, questionId, visited ? "ANSWERED" : "NOT_VISITED");
            jdbc.update("""
                    insert into attempt_question_scores (attempt_id, question_id, section_id, subject, outcome, marks)
                    select ?, ?, tq.test_section_id, 'Physics', ?, ? from test_questions tq where tq.question_row_id = ?
                    """, attemptId, questionId, outcome, !visited ? 0 : correct ? 4 : -1, questionId);
        }
        // The stored total is set directly rather than summed from the answers, so the percentage in the test
        // stays easy to read.
        jdbc.update("insert into attempt_subject_scores (attempt_id, subject, marks) values (?, 'Physics', 1)",
                attemptId);
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }
}
