package in.jeeplatform.backend.consent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;

import in.jeeplatform.backend.PostgresTestConfiguration;

import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** The consent journeys through the HTTP API, with the email captured by an in-JVM mail server. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ConsentJourneysIT {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String PARENT_EMAIL = "meena@parent.example";
    private static final String STUDENT_EMAIL = "asha@students.example";
    private static final String AGREE_BODY = "{\"parentName\":\"Meena Rao\"}";
    private static final Pattern TOKEN = Pattern.compile("/consent/([A-Za-z0-9_-]+)");

    @RegisterExtension
    static final GreenMailExtension MAIL = new GreenMailExtension(ServerSetupTest.SMTP.dynamicPort())
            .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void mailServer(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", () -> MAIL.getSmtp().getPort());
        registry.add("app.consent.mail-from", () -> "noreply@jee.example");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession admin;

    @BeforeEach
    void resetState() throws Exception {
        MAIL.purgeEmailFromAllMailboxes();
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where role = 'STUDENT' or email = 'admin@consent.test'");
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@consent.test', ?, 'Site Admin')", new BCryptPasswordEncoder().encode(PASSWORD));
        admin = signIn("admin@consent.test", PASSWORD);
    }

    @Test
    void addingAStudentSendsTheParentALinkByEmail() throws Exception {
        addStudent();

        MimeMessage[] received = MAIL.getReceivedMessages();
        assertEquals(1, received.length);
        assertEquals(PARENT_EMAIL, received[0].getAllRecipients()[0].toString());
        String token = tokenIn(received[0]);
        mockMvc.perform(get("/api/consent/" + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("Asha Rao"));
    }

    @Test
    void agreeingThroughTheEmailedLinkGivesConsent() throws Exception {
        long studentId = addStudent();

        agree(lastToken()).andExpect(status().isOk());

        assertEquals("GIVEN", consentStatusOf(studentId));
        assertEquals(1, jdbc.queryForObject("select count(*) from consents where student_id = ?", Integer.class,
                studentId));
    }

    @Test
    void anExpiredLinkIsRefusedAsGone() throws Exception {
        long studentId = addStudent();
        String token = lastToken();
        jdbc.update("update consent_requests set sent_at = now() - interval '9 days', "
                + "expires_at = now() - interval '2 days' where student_id = ?", studentId);

        mockMvc.perform(get("/api/consent/" + token)).andExpect(status().isGone());
        agree(token).andExpect(status().isGone()).andExpect(jsonPath("$.code").value("GONE"));
        assertEquals("WAITING", consentStatusOf(studentId));
    }

    @Test
    void resendingEmailsANewLinkAndRefusesTheOldOne() throws Exception {
        long studentId = addStudent();
        String oldToken = lastToken();

        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent-link").session(admin))
                .andExpect(status().isNoContent());

        assertEquals(2, MAIL.getReceivedMessages().length);
        String newToken = lastToken();
        assertFalse(oldToken.equals(newToken));
        mockMvc.perform(get("/api/consent/" + oldToken)).andExpect(status().isGone());
        mockMvc.perform(get("/api/consent/" + newToken)).andExpect(status().isOk());
    }

    @Test
    void withdrawingConsentLeavesTheStudentWaitingAgain() throws Exception {
        long studentId = addStudent();
        agree(lastToken()).andExpect(status().isOk());
        jdbc.update("update accounts set must_change_password = false where id = ?", studentId);
        MockHttpSession student = signIn(STUDENT_EMAIL, temporaryPasswordOf(studentId));
        mockMvc.perform(get("/api/me/consent").session(student)).andExpect(jsonPath("$.given").value(true));

        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent/withdraw").session(admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/me/consent").session(student)).andExpect(jsonPath("$.given").value(false));
        assertEquals("WITHDRAWN", consentStatusOf(studentId));
    }

    @Test
    void deletingAStudentErasesTheParentNameAndKillsTheLinks() throws Exception {
        long studentId = addStudent();
        String token = lastToken();
        agree(token).andExpect(status().isOk());
        addLinkFor(studentId);

        mockMvc.perform(delete("/api/admin/students/" + studentId).session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + STUDENT_EMAIL + "\"}"))
                .andExpect(status().isNoContent());

        // The consent stays as proof, without the parent's name.
        assertEquals(1, count("consents", studentId));
        assertEquals(null, jdbc.queryForObject("select parent_name from consents where student_id = ?",
                String.class, studentId));
        assertEquals(0, count("consent_requests", studentId));
        mockMvc.perform(get("/api/consent/" + token)).andExpect(status().isNotFound());
    }

    private void addLinkFor(long studentId) throws Exception {
        // A link left unused alongside the given consent must go with the student too.
        jdbc.update("insert into consent_requests (student_id, token_hash, sent_to) values (?, 'unused-hash', ?)",
                studentId, PARENT_EMAIL);
    }

    private int count(String table, long studentId) {
        return jdbc.queryForObject("select count(*) from " + table + " where student_id = ?", Integer.class,
                studentId);
    }

    private long addStudent() throws Exception {
        String body = "{\"displayName\":\"Asha Rao\",\"email\":\"" + STUDENT_EMAIL
                + "\",\"targetExam\":\"MAIN\",\"targetYear\":2027,\"parentName\":\"Meena Rao\""
                + ",\"parentEmail\":\"" + PARENT_EMAIL + "\"}";
        MvcResult result = mockMvc.perform(post("/api/admin/students").session(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return jdbc.queryForObject("select id from accounts where email = ?", Long.class, STUDENT_EMAIL);
    }

    private String temporaryPasswordOf(long studentId) throws Exception {
        String temporary = "Temp-pass-" + studentId + "-xyz";
        jdbc.update("update accounts set password_hash = ? where id = ?",
                new BCryptPasswordEncoder().encode(temporary), studentId);
        return temporary;
    }

    private MockHttpSession signIn(String email, String password) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    private org.springframework.test.web.servlet.ResultActions agree(String token) throws Exception {
        return mockMvc.perform(post("/api/consent/" + token).contentType(MediaType.APPLICATION_JSON)
                .content(AGREE_BODY));
    }

    private String consentStatusOf(long studentId) throws Exception {
        MvcResult list = mockMvc.perform(get("/api/admin/students").session(admin)).andExpect(status().isOk())
                .andReturn();
        String json = list.getResponse().getContentAsString();
        Matcher row = Pattern.compile("\\{\"id\":" + studentId + ",.*?\"consentStatus\":\"([A-Z]+)\"").matcher(json);
        assertTrue(row.find(), json);
        return row.group(1);
    }

    private String lastToken() throws Exception {
        MimeMessage[] received = MAIL.getReceivedMessages();
        return tokenIn(received[received.length - 1]);
    }

    private static String tokenIn(MimeMessage message) throws Exception {
        Matcher matcher = TOKEN.matcher(String.valueOf(message.getContent()));
        assertTrue(matcher.find(), "the email carries the consent link");
        return matcher.group(1);
    }
}
