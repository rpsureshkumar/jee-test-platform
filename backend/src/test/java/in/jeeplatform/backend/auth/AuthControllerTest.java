package in.jeeplatform.backend.auth;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class AuthControllerTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private org.springframework.core.env.Environment environment;

    @BeforeEach
    void resetAccounts() {
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email like '%@test.example'");
        createAccount("STUDENT", "asha@test.example", "Asha Rao", "ACTIVE");
        createAccount("ADMIN", "admin@test.example", "Site Admin", "ACTIVE");
        createAccount("STUDENT", "off@test.example", "Disabled Student", "DISABLED");
    }

    @Test
    void validStudentSignsInAndMeReturnsRoleAndDisplayName() throws Exception {
        MockHttpSession session = signIn("asha@test.example", PASSWORD);

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.displayName").value("Asha Rao"));
    }

    @Test
    void emailIsMatchedIgnoringCaseAndSurroundingSpaces() throws Exception {
        mockMvc.perform(signInRequest(" Asha@Test.Example ", PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void wrongPasswordReturns401WithStandardMessage() throws Exception {
        mockMvc.perform(signInRequest("asha@test.example", "nope"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is wrong"));
    }

    @Test
    void unknownEmailAndDisabledAccountGetTheSameAnswerAsWrongPassword() throws Exception {
        mockMvc.perform(signInRequest("nobody@test.example", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is wrong"));
        mockMvc.perform(signInRequest("off@test.example", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is wrong"));
    }

    @Test
    void missingFieldsReturn400() throws Exception {
        mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void responseNeverContainsThePasswordHash() throws Exception {
        mockMvc.perform(signInRequest("asha@test.example", PASSWORD))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(not(containsString("$2"))));
    }

    @Test
    void sessionCookieIsHttpOnlySecureAndSameSiteLax() throws Exception {
        // MockMvc uses a mock session and sends no cookie, so the servlet container settings are checked directly.
        org.junit.jupiter.api.Assertions.assertEquals("true",
                environment.getProperty("server.servlet.session.cookie.http-only"));
        org.junit.jupiter.api.Assertions.assertEquals("true",
                environment.getProperty("server.servlet.session.cookie.secure"));
        org.junit.jupiter.api.Assertions.assertEquals("lax",
                environment.getProperty("server.servlet.session.cookie.same-site"));
    }

    @Test
    void meWithoutSessionReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void signOutEndsTheSession() throws Exception {
        MockHttpSession session = signIn("asha@test.example", PASSWORD);

        mockMvc.perform(post("/api/auth/sign-out").session(session)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void fifthFailureLocksSignInEvenForTheCorrectPassword() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(signInRequest("asha@test.example", "wrong")).andExpect(status().isUnauthorized());
        }

        mockMvc.perform(signInRequest("asha@test.example", PASSWORD))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("SIGN_IN_LOCKED"));
        mockMvc.perform(signInRequest("admin@test.example", PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void studentSessionGets403OnAdminPaths() throws Exception {
        MockHttpSession session = signIn("asha@test.example", PASSWORD);

        mockMvc.perform(get("/api/admin/students").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/API/Admin/students").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api//admin/students").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/auth/../admin/students").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void anonymousGets401OnAdminPaths() throws Exception {
        mockMvc.perform(get("/api/admin/students")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminSessionPassesTheRoleCheck() throws Exception {
        MockHttpSession session = signIn("admin@test.example", PASSWORD);

        // No handler exists at this path, so passing the check shows up as the ordinary 404.
        mockMvc.perform(get("/api/admin/nothing-here").session(session)).andExpect(status().isNotFound());
    }

    @Test
    void changePasswordReplacesTheTemporaryPasswordAndClearsTheFlag() throws Exception {
        jdbc.update("update accounts set must_change_password = true where email = 'asha@test.example'");
        MockHttpSession session = signIn("asha@test.example", PASSWORD);
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        mockMvc.perform(changePasswordRequest(session, PASSWORD, "a-brand-new-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false));

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
        mockMvc.perform(signInRequest("asha@test.example", PASSWORD)).andExpect(status().isUnauthorized());
        mockMvc.perform(signInRequest("asha@test.example", "a-brand-new-secret")).andExpect(status().isOk());
    }

    @Test
    void changePasswordRejectsAShortNewPassword() throws Exception {
        MockHttpSession session = signIn("asha@test.example", PASSWORD);

        mockMvc.perform(changePasswordRequest(session, PASSWORD, "short6"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Use at least 10 characters"));
    }

    @Test
    void changePasswordRejectsTheSamePasswordAndAWrongCurrentPassword() throws Exception {
        MockHttpSession session = signIn("asha@test.example", PASSWORD);

        mockMvc.perform(changePasswordRequest(session, PASSWORD, PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));
        mockMvc.perform(changePasswordRequest(session, "not-the-password", "a-brand-new-secret"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_WRONG"));
    }

    @Test
    void changePasswordWithoutSessionReturns401() throws Exception {
        mockMvc.perform(post("/api/auth/change-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"x\",\"newPassword\":\"a-brand-new-secret\"}"))
                .andExpect(status().isUnauthorized());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder changePasswordRequest(
            MockHttpSession session, String current, String next) {
        return post("/api/auth/change-password").session(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}");
    }

    private MockHttpSession signIn(String email, String password) throws Exception {
        return (MockHttpSession) mockMvc.perform(signInRequest(email, password))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder signInRequest(
            String email, String password) {
        return post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private void createAccount(String role, String email, String displayName, String status) {
        jdbc.update("insert into accounts (role, email, password_hash, display_name, status) values (?, ?, ?, ?, ?)",
                role, email, new BCryptPasswordEncoder().encode(PASSWORD), displayName, status);
    }
}
