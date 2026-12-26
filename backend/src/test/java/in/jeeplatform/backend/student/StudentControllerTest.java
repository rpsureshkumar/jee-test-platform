package in.jeeplatform.backend.student;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class StudentControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String VALID_BODY = body("Asha Rao", "asha@students.example", "meena@parent.example");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession admin;

    @BeforeEach
    void resetAccounts() throws Exception {
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email like '%@students.example' or email = 'admin@students.test'");
        jdbc.update("delete from accounts where role = 'STUDENT'");
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@students.test', ?, 'Site Admin')", new BCryptPasswordEncoder().encode(PASSWORD));
        admin = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@students.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    @Test
    void withFourActiveStudentsTheFifthIsCreatedOnFreePlanWithTemporaryPassword() throws Exception {
        addStudents(4);

        mockMvc.perform(post("/api/admin/students").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.student.plan").value("free"))
                .andExpect(jsonPath("$.student.status").value("ACTIVE"))
                .andExpect(jsonPath("$.student.mustChangePassword").value(true))
                .andExpect(jsonPath("$.temporaryPassword").isString());
    }

    @Test
    void withFiveActiveStudentsAnotherReturns409() throws Exception {
        addStudents(5);

        mockMvc.perform(post("/api/admin/students").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You already have 5 active students"));
    }

    @Test
    void disablingAStudentFreesASlot() throws Exception {
        addStudents(5);
        long firstId = jdbc.queryForObject("select min(id) from accounts where role = 'STUDENT'", Long.class);

        mockMvc.perform(post("/api/admin/students/" + firstId + "/disable").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));
        mockMvc.perform(post("/api/admin/students").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void missingParentEmailReturns400() throws Exception {
        String missing = VALID_BODY.replace(",\"parentEmail\":\"meena@parent.example\"", "");

        mockMvc.perform(post("/api/admin/students").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(missing))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parent email is required"));
    }

    @Test
    void displayNameLengthIsChecked() throws Exception {
        mockMvc.perform(post("/api/admin/students").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body("A", "a@students.example", "p@parent.example")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Display name must be 2 to 40 characters"));
    }

    @Test
    void duplicateEmailReturns409() throws Exception {
        add("asha@students.example");

        mockMvc.perform(post("/api/admin/students").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Other", "ASHA@students.example", "p@parent.example")))
                .andExpect(status().isConflict());
    }

    @Test
    void newStudentCanSignInWithTheTemporaryPasswordAndIsToldToChangeIt() throws Exception {
        String response = add("asha@students.example");
        String password = com.jayway.jsonpath.JsonPath.read(response, "$.temporaryPassword");

        mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@students.example\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    void listReturnsStudentsWithoutPasswordData() throws Exception {
        addStudents(2);

        mockMvc.perform(get("/api/admin/students").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(content().string(not(containsString("$2"))))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    void updateChangesFieldsAndKeepsPhoneOptional() throws Exception {
        long id = idOf(add("asha@students.example"));

        mockMvc.perform(put("/api/admin/students/" + id).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Asha R", "asha@students.example", "new@parent.example")
                                .replace("\"targetYear\":2027", "\"targetYear\":2028")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Asha R"))
                .andExpect(jsonPath("$.targetYear").value(2028))
                .andExpect(jsonPath("$.parentEmail").value("new@parent.example"))
                .andExpect(jsonPath("$.parentPhone").doesNotExist());
    }

    @Test
    void updateCanHideAStudentAndLaterEditsKeepTheFlag() throws Exception {
        long id = idOf(add("asha@students.example"));
        String hidden = body("Asha R", "asha@students.example", "new@parent.example")
                .replaceFirst("\\}$", ",\"hiddenFromLeaderboard\":true}");

        mockMvc.perform(put("/api/admin/students/" + id).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(hidden))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hiddenFromLeaderboard").value(true));

        mockMvc.perform(put("/api/admin/students/" + id).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Asha R", "asha@students.example", "new@parent.example")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hiddenFromLeaderboard").value(true));
    }

    @Test
    void updateOfUnknownStudentReturns404()throws Exception {
        mockMvc.perform(put("/api/admin/students/999999").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void resetPasswordReturnsANewPasswordThatWorks() throws Exception {
        long id = idOf(add("asha@students.example"));

        String response = mockMvc.perform(post("/api/admin/students/" + id + "/reset-password").session(admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String password = com.jayway.jsonpath.JsonPath.read(response, "$.temporaryPassword");

        mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@students.example\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void disabledStudentCannotSignIn() throws Exception {
        String response = add("asha@students.example");
        String password = com.jayway.jsonpath.JsonPath.read(response, "$.temporaryPassword");
        mockMvc.perform(post("/api/admin/students/" + idOf(response) + "/disable").session(admin))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@students.example\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentRoleIsForbidden() throws Exception {
        String response = add("asha@students.example");
        String password = com.jayway.jsonpath.JsonPath.read(response, "$.temporaryPassword");
        MockHttpSession student = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@students.example\",\"password\":\"" + password + "\"}"))
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(get("/api/admin/students").session(student)).andExpect(status().isForbidden());
        assertEquals(1, jdbc.queryForObject("select count(*) from students", Integer.class));
    }

    @Test
    void deletingAStudentLeavesNoNameEmailOrParentContactAndKeepsAnonymousConsent() throws Exception {
        String response = add("asha@students.example");
        long id = idOf(response);
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Meena Rao', max(version), 'EMAIL_LINK' from consent_notices", id);
        jdbc.update("insert into sign_in_failures (email) values ('asha@students.example')");

        mockMvc.perform(delete("/api/admin/students/" + id).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"Asha@Students.example\"}"))
                .andExpect(status().isNoContent());

        assertEquals(0, count("accounts where id = " + id));
        assertEquals(0, count("students where account_id = " + id));
        assertEquals(0, count("consent_requests where student_id = " + id));
        assertEquals(0, count("account_plans where account_id = " + id));
        assertEquals(0, count("sign_in_failures where email = 'asha@students.example'"));
        assertEquals(1, count("consents where student_id = " + id + " and parent_name is null"));
        assertEquals(1, count("audit_log where action = 'STUDENT_DELETED' and target_id = " + id));
    }

    @Test
    void deleteWithWrongEmailReturns400AndKeepsTheStudent() throws Exception {
        long id = idOf(add("asha@students.example"));

        mockMvc.perform(delete("/api/admin/students/" + id).session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"other@students.example\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Type the student's email to confirm"));
        mockMvc.perform(delete("/api/admin/students/" + id).session(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Type the student's email to confirm"));

        assertEquals(1, count("accounts where id = " + id));
        assertEquals(0, count("audit_log where action = 'STUDENT_DELETED' and target_id = " + id));
    }

    @Test
    void deleteOfUnknownStudentReturns404() throws Exception {
        mockMvc.perform(delete("/api/admin/students/999999").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@students.example\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listShowsWaitingForAStudentWithNoConsent() throws Exception {
        add("asha@students.example");

        mockMvc.perform(get("/api/admin/students").session(admin))
                .andExpect(jsonPath("$[0].consentStatus").value("WAITING"))
                .andExpect(jsonPath("$[0].consented").value(false))
                .andExpect(jsonPath("$[0].consentedAt").doesNotExist());
    }

    @Test
    void listShowsGivenWithTheDateWhenConsentIsActive() throws Exception {
        long id = idOf(add("asha@students.example"));
        insertConsent(id);

        mockMvc.perform(get("/api/admin/students").session(admin))
                .andExpect(jsonPath("$[0].consentStatus").value("GIVEN"))
                .andExpect(jsonPath("$[0].consented").value(true))
                .andExpect(jsonPath("$[0].consentedAt").isString());
    }

    @Test
    void listShowsWithdrawnWhenTheLatestConsentIsWithdrawn() throws Exception {
        long id = idOf(add("asha@students.example"));
        insertConsent(id);
        jdbc.update("update consents set withdrawn_at = now() where student_id = ?", id);

        mockMvc.perform(get("/api/admin/students").session(admin))
                .andExpect(jsonPath("$[0].consentStatus").value("WITHDRAWN"))
                .andExpect(jsonPath("$[0].consented").value(false));
    }

    @Test
    void studentSeesWhetherConsentIsGiven() throws Exception {
        String response = add("asha@students.example");
        MockHttpSession student = signIn("asha@students.example", com.jayway.jsonpath.JsonPath.read(response,
                "$.temporaryPassword"));

        mockMvc.perform(get("/api/me/consent").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.given").value(false));

        insertConsent(idOf(response));
        mockMvc.perform(get("/api/me/consent").session(student))
                .andExpect(jsonPath("$.given").value(true));
    }

    @Test
    void consentStatusRequiresSignIn() throws Exception {
        mockMvc.perform(get("/api/me/consent")).andExpect(status().isUnauthorized());
    }

    private void insertConsent(long studentId) {
        jdbc.update("insert into consents (student_id, parent_name, notice_version, method) "
                + "select ?, 'Meena Rao', max(version), 'EMAIL_LINK' from consent_notices", studentId);
    }

    private MockHttpSession signIn(String email, String password) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private int count(String fromClause) {
        return jdbc.queryForObject("select count(*) from " + fromClause, Integer.class);
    }

    private void addStudents(int count) throws Exception {
        for (int index = 0; index < count; index++) {
            add("student" + index + "@students.example");
        }
    }

    private String add(String email) throws Exception {
        return mockMvc.perform(post("/api/admin/students").session(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Student", email, "parent@parent.example")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private static long idOf(String createdResponse) {
        return ((Number) com.jayway.jsonpath.JsonPath.read(createdResponse, "$.student.id")).longValue();
    }

    private static String body(String displayName, String email, String parentEmail) {
        return "{\"displayName\":\"" + displayName + "\",\"email\":\"" + email
                + "\",\"targetExam\":\"MAIN\",\"targetYear\":2027,\"parentName\":\"Parent\""
                + ",\"parentEmail\":\"" + parentEmail + "\"}";
    }
}
