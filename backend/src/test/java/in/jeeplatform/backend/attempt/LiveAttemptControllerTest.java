package in.jeeplatform.backend.attempt;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class LiveAttemptControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String EMAIL = "student@liveattempt.test";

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

    @BeforeEach
    void prepare() {
        clean();
        studentId = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', ?, ?, 'Student') returning id
                """, Long.class, EMAIL, new BCryptPasswordEncoder().encode(PASSWORD));
        jdbc.update("insert into students (account_id, target_exam, target_year, parent_name, parent_email) "
                + "values (?, 'MAIN', 2027, 'Parent', 'parent@example.com')", studentId);
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Parent', max(version), 'EMAIL_LINK' from consent_notices", studentId);
        testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Live paper', 180, ?) returning id
                """, Long.class, studentId);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts");
        jdbc.update("delete from live_tests");
        jdbc.update("delete from tests");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from consents where student_id in (select id from accounts where email = ?)", EMAIL);
        jdbc.update("delete from accounts where email = ?", EMAIL);
    }

    @Test
    void startingTwentyMinutesIntoTheWindowEndsTheAttemptAtTheCommonEnd() throws Exception {
        Instant windowStart = now().minus(20, ChronoUnit.MINUTES);
        Instant windowEnd = windowStart.plus(3, ChronoUnit.HOURS);
        long liveTestId = scheduleLiveTest(windowStart, windowEnd);

        var body = objectMapper.readTree(mockMvc
                .perform(post("/api/live-tests/{id}/attempts", liveTestId).session(signIn()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andReturn().getResponse().getContentAsString());

        assertEquals(windowEnd, Instant.parse(body.get("endsAt").asString()));
        assertEquals(160 * 60, body.get("secondsRemaining").asLong(), 5);
        assertEquals(liveTestId, jdbc.queryForObject("select live_test_id from attempts", Long.class));
    }

    @Test
    void startingBeforeTheStartTimeReturns409WithTheStartTime() throws Exception {
        Instant windowStart = now().plus(5, ChronoUnit.MINUTES);
        long liveTestId = scheduleLiveTest(windowStart, windowStart.plus(3, ChronoUnit.HOURS));
        String expected = DateTimeFormatter.ofPattern("HH:mm").format(windowStart.atZone(ZoneId.of("Asia/Kolkata")));

        mockMvc.perform(post("/api/live-tests/{id}/attempts", liveTestId).session(signIn()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This test starts at " + expected));
        assertEquals(0, jdbc.queryForObject("select count(*) from attempts", Integer.class));
    }

    @Test
    void startingAfterTheEndReturns409TestHasEnded() throws Exception {
        Instant windowEnd = now().minus(1, ChronoUnit.MINUTES);
        long liveTestId = scheduleLiveTest(windowEnd.minus(3, ChronoUnit.HOURS), windowEnd);

        mockMvc.perform(post("/api/live-tests/{id}/attempts", liveTestId).session(signIn()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This test has ended"));
        assertEquals(0, jdbc.queryForObject("select count(*) from attempts", Integer.class));
    }

    @Test
    void startingAgainInsideTheWindowReturnsTheSameAttempt() throws Exception {
        long liveTestId = scheduleLiveTest(now().minus(1, ChronoUnit.MINUTES), now().plus(3, ChronoUnit.HOURS));
        MockHttpSession session = signIn();

        mockMvc.perform(post("/api/live-tests/{id}/attempts", liveTestId).session(session))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/live-tests/{id}/attempts", liveTestId).session(session))
                .andExpect(status().isOk());

        assertEquals(1, jdbc.queryForObject("select count(*) from attempts", Integer.class));
    }

    @Test
    void openAttemptsAreAutoSubmittedOnceTheWindowCloses() throws Exception {
        long liveTestId = scheduleLiveTest(now().minus(1, ChronoUnit.MINUTES), now().plus(3, ChronoUnit.HOURS));
        mockMvc.perform(post("/api/live-tests/{id}/attempts", liveTestId).session(signIn()))
                .andExpect(status().isCreated());
        // Move the window end into the past, as if the end time had arrived.
        jdbc.update("update attempts set started_at = now() - interval '2 hours', "
                + "ends_at = now() - interval '1 second'");

        autoSubmitJob.run();

        assertEquals("AUTO_SUBMITTED", jdbc.queryForObject("select status from attempts", String.class));
    }

    @Test
    void anUnknownLiveTestReturns404() throws Exception {
        mockMvc.perform(post("/api/live-tests/{id}/attempts", 987654).session(signIn()))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutParentConsentStartingReturns403() throws Exception {
        long liveTestId = scheduleLiveTest(now().minus(1, ChronoUnit.MINUTES), now().plus(3, ChronoUnit.HOURS));
        jdbc.update("delete from consents");

        mockMvc.perform(post("/api/live-tests/{id}/attempts", liveTestId).session(signIn()))
                .andExpect(status().isForbidden());
    }

    @Test
    void upcomingMarksTheTestsTheStudentJoined() throws Exception {
        long joinedId = scheduleLiveTest(now().minus(1, ChronoUnit.MINUTES), now().plus(3, ChronoUnit.HOURS));
        scheduleLiveTest(now().plus(5, ChronoUnit.HOURS), now().plus(8, ChronoUnit.HOURS));
        MockHttpSession session = signIn();
        mockMvc.perform(post("/api/live-tests/{id}/attempts", joinedId).session(session))
                .andExpect(status().isCreated());
        long attemptId = jdbc.queryForObject("select id from attempts", Long.class);

        mockMvc.perform(get("/api/live-tests/upcoming").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serverNow").exists())
                .andExpect(jsonPath("$.liveTests", hasSize(2)))
                .andExpect(jsonPath("$.liveTests[0].status").value("LIVE"))
                .andExpect(jsonPath("$.liveTests[0].joined").value(true))
                .andExpect(jsonPath("$.liveTests[0].attemptId").value(attemptId))
                .andExpect(jsonPath("$.liveTests[1].status").value("SCHEDULED"))
                .andExpect(jsonPath("$.liveTests[1].joined").value(false))
                .andExpect(jsonPath("$.liveTests[1].attemptId").doesNotExist())
                .andExpect(jsonPath("$.liveTests[1].durationMinutes").value(180));
    }

    @Test
    void upcomingKeepsTestsEndedWithinSevenDaysAndDropsOlderOnes() throws Exception {
        scheduleLiveTest(now().minus(2, ChronoUnit.DAYS).minus(3, ChronoUnit.HOURS),
                now().minus(2, ChronoUnit.DAYS));
        scheduleLiveTest(now().minus(8, ChronoUnit.DAYS).minus(3, ChronoUnit.HOURS),
                now().minus(8, ChronoUnit.DAYS));

        mockMvc.perform(get("/api/live-tests/upcoming").session(signIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liveTests", hasSize(1)))
                .andExpect(jsonPath("$.liveTests[0].status").value("ENDED"))
                .andExpect(jsonPath("$.liveTests[0].joined").value(false))
                .andExpect(jsonPath("$.liveTests[0].attemptId").doesNotExist());
    }

    @Test
    void withoutASessionTheRequestsAreRefused() throws Exception {
        mockMvc.perform(get("/api/live-tests/upcoming")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/live-tests/{id}/attempts", 1)).andExpect(status().isUnauthorized());
    }

    // PostgreSQL keeps microseconds; the JVM clock on Linux has nanoseconds, so compare at database precision.
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private long scheduleLiveTest(Instant startsAt, Instant endsAt) {
        return jdbc.queryForObject("""
                insert into live_tests (test_id, title, starts_at, ends_at, created_by)
                values (?, 'Live mock', ?, ?, ?) returning id
                """, Long.class, testId, Timestamp.from(startsAt), Timestamp.from(endsAt), studentId);
    }

    private MockHttpSession signIn() throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }
}
