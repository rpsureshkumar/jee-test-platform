package in.jeeplatform.backend.livetest;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.ZoneId;
import java.time.ZonedDateTime;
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
class LiveTestControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String ADMIN_EMAIL = "admin@live-test.example";
    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession admin;
    private long adminId;
    private long paperId;

    @BeforeEach
    void prepare() throws Exception {
        clean();
        adminId = jdbc.queryForObject("insert into accounts (role, email, password_hash, display_name) values "
                + "('ADMIN', ?, ?, 'Live Admin') returning id", Long.class, ADMIN_EMAIL,
                new BCryptPasswordEncoder().encode(PASSWORD));
        paperId = jdbc.queryForObject("insert into tests (kind, exam_pattern, title, duration_minutes, created_by) "
                + "values ('FULL_PAPER', 'MAIN', 'Mock 1', 180, ?) returning id", Long.class, adminId);
        admin = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + ADMIN_EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from live_tests");
        jdbc.update("delete from tests where title = 'Mock 1'");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email in (?, 'invited@live-test.example', "
                + "'withdrawn@live-test.example', 'plain@live-test.example')", ADMIN_EMAIL);
    }

    @Test
    void aThreeHourWindowForAThreeHourPaperIsSavedAndListed() throws Exception {
        ZonedDateTime start = tomorrowAt(9);

        mockMvc.perform(post("/api/admin/live-tests").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(paperId, "Sunday mock", start, start.plusHours(3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Sunday mock"))
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.durationMinutes").value(180))
                .andExpect(jsonPath("$.startTime", org.hamcrest.Matchers.containsString("T09:00")))
                .andExpect(jsonPath("$.startTime", org.hamcrest.Matchers.endsWith("+05:30")));

        mockMvc.perform(get("/api/admin/live-tests").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Sunday mock"));
    }

    @Test
    void aOneHourWindowForAThreeHourPaperIsRefused() throws Exception {
        ZonedDateTime start = tomorrowAt(9);

        mockMvc.perform(post("/api/admin/live-tests").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(paperId, "Too short", start, start.plusHours(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The window is shorter than the test duration"));
    }

    @Test
    void aStartInThePastIsRefused() throws Exception {
        ZonedDateTime start = ZonedDateTime.now(KOLKATA).minusHours(1);

        mockMvc.perform(post("/api/admin/live-tests").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(paperId, "Past", start, start.plusHours(4))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The start time must be in the future"));
    }

    @Test
    void missingFieldsAreReportedAsValidationErrors() throws Exception {
        mockMvc.perform(post("/api/admin/live-tests").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void anUnknownTestIsRefused() throws Exception {
        ZonedDateTime start = tomorrowAt(9);

        mockMvc.perform(post("/api/admin/live-tests").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(paperId + 1000, "Nothing", start, start.plusHours(4))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Test not found"));
    }

    @Test
    void onlyActiveStudentsWithStandingConsentAreInvited() throws Exception {
        addStudent("invited@live-test.example", false);
        addStudent("withdrawn@live-test.example", true);
        addStudentWithoutConsent("plain@live-test.example");
        ZonedDateTime start = tomorrowAt(9);

        mockMvc.perform(post("/api/admin/live-tests").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(paperId, "Invites", start, start.plusHours(3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invitedStudentCount").value(1));
    }

    @Test
    void aScheduledTestCanBeEditedAndDeleted() throws Exception {
        long id = schedule(tomorrowAt(9), tomorrowAt(12));
        ZonedDateTime newStart = tomorrowAt(10);

        mockMvc.perform(put("/api/admin/live-tests/" + id).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(paperId, "Renamed", newStart, newStart.plusHours(4))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed"));
        mockMvc.perform(get("/api/admin/live-tests/" + id).session(admin))
                .andExpect(jsonPath("$.title").value("Renamed"));

        mockMvc.perform(delete("/api/admin/live-tests/" + id).session(admin)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/live-tests/" + id).session(admin)).andExpect(status().isNotFound());
    }

    @Test
    void editingAndDeletingAreLockedOnceTheTestHasStarted() throws Exception {
        long id = schedule(tomorrowAt(9), tomorrowAt(12));
        jdbc.update("update live_tests set starts_at = now() - interval '10 minutes', "
                + "ends_at = now() + interval '3 hours' where id = ?", id);
        ZonedDateTime start = tomorrowAt(10);

        mockMvc.perform(put("/api/admin/live-tests/" + id).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(paperId, "Late edit", start, start.plusHours(4))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LIVE_TEST_STARTED"));
        mockMvc.perform(delete("/api/admin/live-tests/" + id).session(admin)).andExpect(status().isConflict());
        mockMvc.perform(get("/api/admin/live-tests/" + id).session(admin)).andExpect(jsonPath("$.status").value("LIVE"));
    }

    @Test
    void studentsAndAnonymousCallersCannotUseTheEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/live-tests")).andExpect(status().isUnauthorized());
        addStudentWithoutConsent("plain@live-test.example");
        MockHttpSession student = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"plain@live-test.example\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(get("/api/admin/live-tests").session(student)).andExpect(status().isForbidden());
    }

    private long schedule(ZonedDateTime start, ZonedDateTime end) throws Exception {
        String response = mockMvc.perform(post("/api/admin/live-tests").session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body(paperId, "Sunday mock", start, end)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(response, "$.id")).longValue();
    }

    private void addStudent(String email, boolean withdrawn) {
        long studentId = addStudentWithoutConsent(email);
        jdbc.update("insert into consent_notices (version, text) values ('live-test-v1', 'notice') "
                + "on conflict (version) do nothing");
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "values (?, 'Parent', 'live-test-v1', 'EMAIL_LINK')", studentId);
        if (withdrawn) {
            jdbc.update("update consents set withdrawn_at = now() where student_id = ?", studentId);
        }
    }

    private long addStudentWithoutConsent(String email) {
        long studentId = jdbc.queryForObject("insert into accounts (role, email, password_hash, display_name) "
                + "values ('STUDENT', ?, ?, 'Student') returning id", Long.class, email,
                new BCryptPasswordEncoder().encode(PASSWORD));
        jdbc.update("insert into students (account_id, target_exam, target_year, parent_name, parent_email) "
                + "values (?, 'MAIN', 2028, 'Parent', 'parent@live-test.example')", studentId);
        return studentId;
    }

    private static ZonedDateTime tomorrowAt(int hour) {
        return ZonedDateTime.now(KOLKATA).plusDays(1).truncatedTo(ChronoUnit.DAYS).plusHours(hour);
    }

    private static String body(long testId, String title, ZonedDateTime start, ZonedDateTime end) {
        return "{\"testId\":" + testId + ",\"title\":\"" + title + "\",\"startTime\":\""
                + start.toOffsetDateTime() + "\",\"endTime\":\"" + end.toOffsetDateTime() + "\"}";
    }
}
