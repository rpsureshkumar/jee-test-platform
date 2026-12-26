package in.jeeplatform.backend.consent;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import in.jeeplatform.backend.PostgresTestConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class ConsentControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String AGREE_BODY = "{\"parentName\":\"Meena Rao\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private ConsentLinkSender sender;

    private MockHttpSession admin;

    @BeforeEach
    void signInAndClean() throws Exception {
        reset(sender);
        jdbc.update("delete from consents");
        jdbc.update("delete from consent_requests");
        jdbc.update("delete from accounts where email like '%@consent.example' or email = 'admin@consent.test'");
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@consent.test', ?, 'Site Admin')", new BCryptPasswordEncoder().encode(PASSWORD));
        admin = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@consent.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
    }

    @Test
    void addingAStudentEmailsTheParentALinkThatShowsTheNotice() throws Exception {
        long studentId = addStudent("asha@consent.example");

        ParentContact parent = lastParent();
        assertEquals("parent@consent.example", parent.parentEmail());
        assertEquals(studentId, parent.studentId());
        mockMvc.perform(get("/api/consent/" + lastToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noticeVersion").value("1.0"))
                .andExpect(jsonPath("$.noticeText").value(containsString("What we collect")))
                .andExpect(jsonPath("$.noticeText").value(containsString("Why")))
                .andExpect(jsonPath("$.noticeText").value(containsString("Who sees it")))
                .andExpect(jsonPath("$.noticeText").value(containsString("How to withdraw")));
    }

    @Test
    void agreeingStoresConsentWithNoticeVersionAndStudentShowsAsConsented() throws Exception {
        long studentId = addStudent("asha@consent.example");

        mockMvc.perform(post("/api/consent/" + lastToken()).contentType(MediaType.APPLICATION_JSON)
                        .content(AGREE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noticeVersion").value("1.0"));

        var row = jdbc.queryForMap("select * from consents where student_id = ?", studentId);
        assertEquals("Meena Rao", row.get("parent_name"));
        assertEquals("1.0", row.get("notice_version"));
        assertEquals("EMAIL_LINK", row.get("method"));
        mockMvc.perform(get("/api/admin/students").session(admin))
                .andExpect(jsonPath("$[0].consented").value(true));
    }

    @Test
    void onlyAHashOfTheTokenIsStored() throws Exception {
        addStudent("asha@consent.example");

        String stored = jdbc.queryForObject("select token_hash from consent_requests", String.class);

        assertNotEquals(lastToken(), stored);
        assertEquals(64, stored.length());
    }

    @Test
    void anExpiredLinkReturns410WithTheExpiryMessage() throws Exception {
        addStudent("asha@consent.example");
        jdbc.update("update consent_requests set sent_at = now() - interval '8 days', "
                + "expires_at = now() - interval '1 day'");

        mockMvc.perform(get("/api/consent/" + lastToken()))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("This link has expired. Ask for a new one."));
        mockMvc.perform(post("/api/consent/" + lastToken()).contentType(MediaType.APPLICATION_JSON)
                        .content(AGREE_BODY))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("This link has expired. Ask for a new one."));
        assertEquals(0, count("consents"));
    }

    @Test
    void aUsedLinkStoresNoSecondConsent() throws Exception {
        addStudent("asha@consent.example");
        String token = lastToken();
        mockMvc.perform(post("/api/consent/" + token).contentType(MediaType.APPLICATION_JSON).content(AGREE_BODY))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/consent/" + token).contentType(MediaType.APPLICATION_JSON).content(AGREE_BODY))
                .andExpect(status().isGone());

        assertEquals(1, count("consents"));
    }

    @Test
    void anUnknownLinkReturns404() throws Exception {
        mockMvc.perform(get("/api/consent/not-a-real-token")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/consent/not-a-real-token").contentType(MediaType.APPLICATION_JSON)
                .content(AGREE_BODY)).andExpect(status().isNotFound());
    }

    @Test
    void aBlankParentNameReturns400AndLeavesTheLinkUnused() throws Exception {
        addStudent("asha@consent.example");

        mockMvc.perform(post("/api/consent/" + lastToken()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentName\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parent name is required"));

        mockMvc.perform(get("/api/consent/" + lastToken())).andExpect(status().isOk());
    }

    @Test
    void resendingEmailsANewLinkAndRetiresTheOldOne() throws Exception {
        long studentId = addStudent("asha@consent.example");
        String firstToken = lastToken();
        reset(sender);

        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent-link").session(admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/consent/" + firstToken)).andExpect(status().isGone());
        mockMvc.perform(get("/api/consent/" + lastToken())).andExpect(status().isOk());
    }

    @Test
    void resendFailureReturns502() throws Exception {
        long studentId = addStudent("asha@consent.example");
        doThrow(new ConsentException(HttpStatus.BAD_GATEWAY, "EMAIL_FAILED", "We could not send the email."))
                .when(sender).send(any(), anyString());

        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent-link").session(admin))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("EMAIL_FAILED"));
    }

    @Test
    void aFailedEmailWhenAddingDoesNotStopTheStudentBeingAdded() throws Exception {
        doThrow(new ConsentException(HttpStatus.BAD_GATEWAY, "EMAIL_FAILED", "down"))
                .when(sender).send(any(), anyString());

        addStudent("asha@consent.example");

        assertEquals(1, count("students"));
    }

    @Test
    void resendIsRefusedOnceConsentIsGiven() throws Exception {
        long studentId = addStudent("asha@consent.example");
        mockMvc.perform(post("/api/consent/" + lastToken()).contentType(MediaType.APPLICATION_JSON)
                .content(AGREE_BODY)).andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent-link").session(admin))
                .andExpect(status().isConflict());
    }

    @Test
    void withdrawingConsentMarksTheStudentAsNotConsentedAndKeepsTheRecord() throws Exception {
        long studentId = addStudent("asha@consent.example");
        mockMvc.perform(post("/api/consent/" + lastToken()).contentType(MediaType.APPLICATION_JSON)
                .content(AGREE_BODY)).andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent/withdraw").session(admin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/admin/students").session(admin))
                .andExpect(jsonPath("$[0].consented").value(false));
        assertEquals(1, count("consents"));
        mockMvc.perform(post("/api/admin/students/" + studentId + "/consent/withdraw").session(admin))
                .andExpect(status().isConflict());
    }

    @Test
    void adminEndpointsNeedAnAdminSession() throws Exception {
        mockMvc.perform(post("/api/admin/students/1/consent-link")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/students/1/consent/withdraw")).andExpect(status().isUnauthorized());
    }

    @Test
    void resendForAnUnknownStudentReturns404() throws Exception {
        mockMvc.perform(post("/api/admin/students/999999/consent-link").session(admin))
                .andExpect(status().isNotFound());
    }

    private long addStudent(String email) throws Exception {
        String response = mockMvc.perform(post("/api/admin/students").session(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Asha\",\"email\":\"" + email + "\",\"targetExam\":\"MAIN\","
                                + "\"targetYear\":2027,\"parentName\":\"Meena\","
                                + "\"parentEmail\":\"parent@consent.example\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(response, "$.student.id")).longValue();
    }

    private ParentContact lastParent() {
        return lastOf(capturedParents());
    }

    private String lastToken() {
        List<String> links = capturedLinks();
        String link = links.get(links.size() - 1);
        return link.substring(link.lastIndexOf('/') + 1);
    }

    private ArgumentCaptor<String> capture() {
        ArgumentCaptor<String> links = ArgumentCaptor.forClass(String.class);
        verify(sender, atLeastOnce()).send(any(), links.capture());
        return links;
    }

    private List<String> capturedLinks() {
        return capture().getAllValues();
    }

    private List<ParentContact> capturedParents() {
        ArgumentCaptor<ParentContact> parents = ArgumentCaptor.forClass(ParentContact.class);
        verify(sender, atLeastOnce()).send(parents.capture(), anyString());
        return parents.getAllValues();
    }

    private static <T> T lastOf(List<T> values) {
        return values.get(values.size() - 1);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }
}
