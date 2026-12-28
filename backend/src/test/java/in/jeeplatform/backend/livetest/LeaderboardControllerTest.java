package in.jeeplatform.backend.livetest;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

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
class LeaderboardControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String DOMAIN = "@leaderboard.test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long testId;
    private long[] studentIds;

    @BeforeEach
    void prepare() {
        clean();
        studentIds = new long[4];
        int[] totals = {200, 180, 180, 150};
        String[] names = {"Asha", "Bala", "Chitra", "Dev"};
        for (int index = 0; index < 4; index++) {
            studentIds[index] = createStudent(names[index], "s" + index + DOMAIN);
        }
        testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Leaderboard paper', 180, ?) returning id
                """, Long.class, studentIds[0]);
        for (int index = 0; index < 4; index++) {
            recordSubmittedAttempt(studentIds[index], totals[index]);
        }
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts");
        jdbc.update("delete from live_tests");
        jdbc.update("delete from tests");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from consents where student_id in (select id from accounts where email like ?)",
                "%" + DOMAIN);
        jdbc.update("delete from accounts where email like ?", "%" + DOMAIN);
    }

    @Test
    void afterTheEndTimeScoresOf200And180And180And150AreRanked1And2And2And4() throws Exception {
        long liveTestId = scheduleLiveTest(Instant.now().minus(4, ChronoUnit.HOURS),
                Instant.now().minus(1, ChronoUnit.HOURS));

        mockMvc.perform(get("/api/live-tests/{id}/leaderboard", liveTestId).session(signIn(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries", hasSize(4)))
                .andExpect(jsonPath("$.entries[0].rank").value(1))
                .andExpect(jsonPath("$.entries[1].rank").value(2))
                .andExpect(jsonPath("$.entries[2].rank").value(2))
                .andExpect(jsonPath("$.entries[3].rank").value(4))
                .andExpect(jsonPath("$.entries[0].displayName").value("Asha"))
                .andExpect(jsonPath("$.entries[0].subjectMarks.Physics").value(100))
                .andExpect(jsonPath("$.entries[1].self").value(true))
                .andExpect(jsonPath("$.entries[0].email").doesNotExist());
    }

    @Test
    void aHiddenStudentIsLeftOutForOthersButSeesTheirOwnRow() throws Exception {
        jdbc.update("update students set hidden_from_leaderboard = true where account_id = ?", studentIds[0]);
        long liveTestId = scheduleLiveTest(Instant.now().minus(4, ChronoUnit.HOURS),
                Instant.now().minus(1, ChronoUnit.HOURS));

        mockMvc.perform(get("/api/live-tests/{id}/leaderboard", liveTestId).session(signIn(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries", hasSize(3)))
                .andExpect(jsonPath("$.entries[0].rank").value(2));
        mockMvc.perform(get("/api/live-tests/{id}/leaderboard", liveTestId).session(signIn(0)))
                .andExpect(jsonPath("$.entries", hasSize(4)))
                .andExpect(jsonPath("$.entries[0].self").value(true));
    }

    @Test
    void beforeTheEndTimeTheLeaderboardReturns409() throws Exception {
        long liveTestId = scheduleLiveTest(Instant.now().minus(1, ChronoUnit.HOURS),
                Instant.now().plus(2, ChronoUnit.HOURS));

        mockMvc.perform(get("/api/live-tests/{id}/leaderboard", liveTestId).session(signIn(1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ranks open when the test ends"));
    }

    @Test
    void anUnknownLiveTestIs404AndNoSessionIs401() throws Exception {
        mockMvc.perform(get("/api/live-tests/{id}/leaderboard", 987654).session(signIn(1)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/live-tests/{id}/leaderboard", 1)).andExpect(status().isUnauthorized());
    }

    private long createStudent(String name, String email) {
        long id = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', ?, ?, ?) returning id
                """, Long.class, email, new BCryptPasswordEncoder().encode(PASSWORD), name);
        jdbc.update("insert into students (account_id, target_exam, target_year, parent_name, parent_email) "
                + "values (?, 'MAIN', 2027, 'Parent', 'parent@example.com')", id);
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Parent', max(version), 'EMAIL_LINK' from consent_notices", id);
        return id;
    }

    private void recordSubmittedAttempt(long studentId, int total) {
        Instant started = Instant.now().minus(4, ChronoUnit.HOURS);
        long attemptId = jdbc.queryForObject("""
                insert into attempts (student_id, test_id, started_at, ends_at, status, submitted_at)
                values (?, ?, ?, ?, 'SUBMITTED', ?) returning id
                """, Long.class, studentId, testId, Timestamp.from(started),
                Timestamp.from(started.plus(3, ChronoUnit.HOURS)), Timestamp.from(started.plus(2, ChronoUnit.HOURS)));
        jdbc.update("insert into attempt_subject_scores (attempt_id, subject, marks) values (?, 'Physics', ?)",
                attemptId, total / 2);
        jdbc.update("insert into attempt_subject_scores (attempt_id, subject, marks) values (?, 'Chemistry', ?)",
                attemptId, total - total / 2);
    }

    private long scheduleLiveTest(Instant startsAt, Instant endsAt) {
        long liveTestId = jdbc.queryForObject("""
                insert into live_tests (test_id, title, starts_at, ends_at, created_by)
                values (?, 'Live mock', ?, ?, ?) returning id
                """, Long.class, testId, Timestamp.from(startsAt), Timestamp.from(endsAt), studentIds[0]);
        jdbc.update("update attempts set live_test_id = ?", liveTestId);
        return liveTestId;
    }

    private MockHttpSession signIn(int studentIndex) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"s" + studentIndex + DOMAIN + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }
}
