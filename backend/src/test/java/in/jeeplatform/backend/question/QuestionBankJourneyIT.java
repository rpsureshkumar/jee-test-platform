package in.jeeplatform.backend.question;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URISyntaxException;
import java.nio.file.Path;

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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The question bank journey through the HTTP API: import the fixture files, filter the list, preview a question.
 * The fixtures hold one file of each type, a draft and an invalid file.
 */
@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class QuestionBankJourneyIT {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String IMPORT = "/api/admin/questions/import";
    private static final String QUESTIONS = "/api/admin/questions";

    @DynamicPropertySource
    static void bankLocation(DynamicPropertyRegistry registry) {
        registry.add("app.question-bank.path", QuestionBankJourneyIT::fixtureBank);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper json = new ObjectMapper();
    private MockHttpSession admin;

    @BeforeEach
    void startFromAnEmptyBank() throws Exception {
        jdbc.update("delete from questions");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email = 'admin@bank-journey.test'");
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@bank-journey.test', ?, 'Site Admin')", new BCryptPasswordEncoder().encode(PASSWORD));
        admin = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@bank-journey.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }

    @Test
    void onlyApprovedFixturesAreImportedAndTheDraftIsReportedAsSkipped() throws Exception {
        mockMvc.perform(post(IMPORT).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(3))
                .andExpect(jsonPath("$.skipped").value(1))
                .andExpect(jsonPath("$.skippedFiles[0].file").value("physics/kinematics/fx-draft.yaml"));

        assertThat(jdbc.queryForObject("select count(*) from questions where question_id = 'fx-draft'", Integer.class))
                .isZero();
        assertThat(jdbc.queryForObject("select count(distinct type) from questions", Integer.class)).isEqualTo(3);
    }

    @Test
    void theInvalidFixtureIsReportedAsFailedAndTheRunStillCompletes() throws Exception {
        mockMvc.perform(post(IMPORT).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.failures", hasSize(1)))
                .andExpect(jsonPath("$.failures[0].file").value("physics/kinematics/fx-invalid.yaml"))
                .andExpect(jsonPath("$.failures[0].reason").value("answer does not match type numerical"))
                .andExpect(jsonPath("$.imported").value(3));

        assertThat(jdbc.queryForObject("select count(*) from questions where question_id = 'fx-invalid'",
                Integer.class)).isZero();
    }

    @Test
    void runningTheImportAgainChangesNothing() throws Exception {
        mockMvc.perform(post(IMPORT).session(admin)).andExpect(status().isOk());

        mockMvc.perform(post(IMPORT).session(admin))
                .andExpect(jsonPath("$.imported").value(0))
                .andExpect(jsonPath("$.unchanged").value(3));
    }

    @Test
    void filteringTheImportedQuestionsNarrowsTheListAndKeepsChapterCounts() throws Exception {
        mockMvc.perform(post(IMPORT).session(admin)).andExpect(status().isOk());

        mockMvc.perform(get(QUESTIONS).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3));
        mockMvc.perform(get(QUESTIONS).param("subject", "Chemistry").session(admin))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.questions[0].questionId").value("fx-single"));
        mockMvc.perform(get(QUESTIONS).param("type", "multiple").session(admin))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.questions[0].questionId").value("fx-multiple"));
        mockMvc.perform(get(QUESTIONS).param("difficulty", "medium").param("year", "2024").session(admin))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.questions[0].questionId").value("fx-numerical"));
        mockMvc.perform(get(QUESTIONS).param("difficulty", "easy").param("year", "2024").session(admin))
                .andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get(QUESTIONS).param("chapter", "logarithms").session(admin))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.chapterCounts", hasSize(3)));
    }

    @Test
    void previewingAQuestionShowsItsStemOptionsAnswerAndSolution() throws Exception {
        mockMvc.perform(post(IMPORT).session(admin)).andExpect(status().isOk());
        long id = idOf("fx-multiple");

        mockMvc.perform(get(QUESTIONS + "/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questionId").value("fx-multiple"))
                .andExpect(jsonPath("$.type").value("multiple"))
                .andExpect(jsonPath("$.status").value("published"))
                .andExpect(jsonPath("$.stem").value("Stem of the multiple-choice fixture."))
                .andExpect(jsonPath("$.options", hasSize(3)))
                .andExpect(jsonPath("$.answer.accepted[0][1]").value("C"))
                .andExpect(jsonPath("$.solution").value("Worked solution of the multiple-choice fixture."));
    }

    @Test
    void previewingAQuestionThatDoesNotExistIsNotFound() throws Exception {
        mockMvc.perform(get(QUESTIONS + "/999999").session(admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void theListRequiresAnAdminSession() throws Exception {
        mockMvc.perform(get(QUESTIONS)).andExpect(status().isUnauthorized());
    }

    private long idOf(String questionId) throws Exception {
        MvcResult list = mockMvc.perform(get(QUESTIONS).session(admin)).andReturn();
        for (JsonNode question : json.readTree(list.getResponse().getContentAsString()).get("questions")) {
            if (questionId.equals(question.get("questionId").asString())) {
                return question.get("id").asLong();
            }
        }
        throw new AssertionError(questionId + " is not in the list");
    }

    private static String fixtureBank() {
        try {
            return Path.of(QuestionBankJourneyIT.class.getResource("/question-fixtures").toURI()).toString();
        } catch (URISyntaxException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
