package in.jeeplatform.backend.audit;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import in.jeeplatform.backend.PostgresTestConfiguration;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class AuditLogControllerTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession admin;

    @BeforeEach
    void signInAdmin() throws Exception {
        jdbc.update("delete from audit_log");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where role = 'STUDENT'");
        jdbc.update("delete from accounts where email = 'admin@audit.test'");
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@audit.test', ?, 'Site Admin')", new BCryptPasswordEncoder().encode(PASSWORD));
        admin = signIn("admin@audit.test", PASSWORD);
    }

    @Test
    void resettingAPasswordShowsTheActionAndStudentIdButNoPassword() throws Exception {
        long studentId = addStudent("asha@audit.example");
        String temporaryPassword = com.jayway.jsonpath.JsonPath.read(
                mockMvc.perform(post("/api/admin/students/" + studentId + "/reset-password").session(admin))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(),
                "$.temporaryPassword");

        mockMvc.perform(get("/api/admin/audit-log").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].action").value("PASSWORD_RESET"))
                .andExpect(jsonPath("$.entries[0].targetId").value(studentId))
                .andExpect(jsonPath("$.entries[0].actorId").isNumber())
                .andExpect(jsonPath("$.entries[0].occurredAt").exists())
                .andExpect(content().string(not(containsString(temporaryPassword))))
                .andExpect(content().string(not(containsString("parent@audit.example"))));
    }

    @Test
    void everyStudentChangeIsLoggedAgainstTheStudent() throws Exception {
        long studentId = addStudent("asha@audit.example");
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/admin/students/" + studentId).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body("asha@audit.example")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/students/" + studentId + "/disable").session(admin))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/audit-log").session(admin))
                .andExpect(jsonPath("$.entries", hasSize(3)))
                .andExpect(jsonPath("$.entries[2].action").value("STUDENT_ADDED"))
                .andExpect(jsonPath("$.entries[1].action").value("STUDENT_EDITED"))
                .andExpect(jsonPath("$.entries[0].action").value("STUDENT_DISABLED"));
    }

    @Test
    void consentWithdrawalIsLogged() throws Exception {
        long studentId = addStudent("asha@audit.example");
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Meena Rao', max(version), 'EMAIL_LINK' from consent_notices", studentId);

        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent/withdraw").session(admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/admin/audit-log").session(admin))
                .andExpect(jsonPath("$.entries[0].action").value("CONSENT_WITHDRAWN"))
                .andExpect(jsonPath("$.entries[0].targetId").value(studentId));
    }

    @Test
    void aFailedActionLeavesNoEntry() throws Exception {
        mockMvc.perform(post("/api/admin/students/999999/reset-password").session(admin))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/admin/audit-log").session(admin))
                .andExpect(jsonPath("$.entries", hasSize(0)));
    }

    @Test
    void entriesComeFiftyToAPageNewestFirst() throws Exception {
        jdbc.update("insert into audit_log (actor_id, action, target_type, target_id) "
                + "select 1, 'STUDENT_EDITED', 'STUDENT', n from generate_series(1, 120) n");

        mockMvc.perform(get("/api/admin/audit-log").session(admin))
                .andExpect(jsonPath("$.entries", hasSize(50)))
                .andExpect(jsonPath("$.total").value(120))
                .andExpect(jsonPath("$.entries[0].targetId").value(120));
        mockMvc.perform(get("/api/admin/audit-log?page=2").session(admin))
                .andExpect(jsonPath("$.entries", hasSize(20)))
                .andExpect(jsonPath("$.page").value(2));
    }

    @Test
    void aNonNumericPageReturns400() throws Exception {
        mockMvc.perform(get("/api/admin/audit-log?page=abc").session(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void aStudentSessionGets403() throws Exception {
        long studentId = addStudent("asha@audit.example");
        String password = com.jayway.jsonpath.JsonPath.read(
                mockMvc.perform(post("/api/admin/students/" + studentId + "/reset-password").session(admin))
                        .andReturn().getResponse().getContentAsString(), "$.temporaryPassword");
        MockHttpSession student = signIn("asha@audit.example", password);

        mockMvc.perform(get("/api/admin/audit-log").session(student)).andExpect(status().isForbidden());
    }

    @Test
    void withoutASessionTheLogIsRefused() throws Exception {
        mockMvc.perform(get("/api/admin/audit-log")).andExpect(status().isUnauthorized());
    }

    private MockHttpSession signIn(String email, String password) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andReturn().getRequest().getSession(false);
    }

    private long addStudent(String email) throws Exception {
        String response = mockMvc.perform(post("/api/admin/students").session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body(email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(response, "$.student.id")).longValue();
    }

    private static String body(String email) {
        return "{\"displayName\":\"Asha\",\"email\":\"" + email + "\",\"targetExam\":\"MAIN\",\"targetYear\":2027,"
                + "\"parentName\":\"Parent\",\"parentEmail\":\"parent@audit.example\"}";
    }
}
