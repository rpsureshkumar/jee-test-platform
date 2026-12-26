package in.jeeplatform.backend.question;

import static org.hamcrest.Matchers.hasSize;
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

@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class QuestionListControllerTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession admin;

    @BeforeEach
    void prepare() throws Exception {
        jdbc.update("delete from questions");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email in ('admin@list.test', 'student@list.test')");
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@list.test', ?, 'Site Admin')", new BCryptPasswordEncoder().encode(PASSWORD));
        admin = signIn("admin@list.test");
    }

    @Test
    void sixtyPhysicsQuestionsGiveTwentyOnPageOneAndATotalOfSixty() throws Exception {
        insertMany("Physics", "kinematics", 40);
        insertMany("Physics", "optics", 20);
        insertMany("Chemistry", "atomic-structure", 5);

        mockMvc.perform(get("/api/admin/questions?subject=Physics").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(20)))
                .andExpect(jsonPath("$.total").value(60))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.pageSize").value(20));
        mockMvc.perform(get("/api/admin/questions?subject=Physics&page=3").session(admin))
                .andExpect(jsonPath("$.questions", hasSize(20)));
        mockMvc.perform(get("/api/admin/questions?subject=Physics&page=4").session(admin))
                .andExpect(jsonPath("$.questions", hasSize(0)));
    }

    @Test
    void filtersNarrowTheListAndChapterCountsIgnoreTheChapterFilter() throws Exception {
        insertMany("Physics", "kinematics", 3);
        insertMany("Physics", "optics", 2);
        jdbc.update("update questions set difficulty = 'hard', year = 2023, exam = 'JEE Main' "
                + "where chapter = 'optics' and number = 1");

        mockMvc.perform(get("/api/admin/questions?chapter=kinematics&type=single&difficulty=easy&exam=JEE Advanced"
                        + "&year=2024").session(admin))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.chapterCounts", hasSize(2)))
                .andExpect(jsonPath("$.chapterCounts[0].chapter").value("kinematics"))
                .andExpect(jsonPath("$.chapterCounts[0].count").value(3))
                .andExpect(jsonPath("$.chapterCounts[1].chapter").value("optics"))
                .andExpect(jsonPath("$.chapterCounts[1].count").value(1));
        mockMvc.perform(get("/api/admin/questions?difficulty=hard&year=2023&exam=JEE Main").session(admin))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void onlyTheLatestVersionOfAQuestionIsListed() throws Exception {
        insertQuestion("q1", "old", "Physics", "kinematics", 1, "2026-01-01T00:00:00Z");
        insertQuestion("q1", "new", "Physics", "kinematics", 1, "2026-02-01T00:00:00Z");

        mockMvc.perform(get("/api/admin/questions").session(admin)).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void thePreviewHasStemOptionsAnswerSolutionAndMediaUrls() throws Exception {
        insertQuestion("q1", "v1", "Physics", "kinematics", 1, "2026-01-01T00:00:00Z");
        long id = jdbc.queryForObject("select id from questions", Long.class);
        jdbc.update("insert into question_media (question_id, path, alt_text) values (?, 'media/q1/a.svg', 'Circuit')",
                id);

        mockMvc.perform(get("/api/admin/questions/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stem").value("Stem"))
                .andExpect(jsonPath("$.options[0].key").value("A"))
                .andExpect(jsonPath("$.answer.accepted[0][0]").value("A"))
                .andExpect(jsonPath("$.solution").value("Solution"))
                .andExpect(jsonPath("$.media[0].url").value("/question-media/media/q1/a.svg"))
                .andExpect(jsonPath("$.media[0].altText").value("Circuit"));
    }

    @Test
    void aNumericalQuestionHasNoOptions() throws Exception {
        jdbc.update("""
                insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                    answer, solution) values ('n1', 'v1', 'JEE Main', 'Physics', 'kinematics', 't', 'easy',
                    'numerical', 'Stem', '{"accepted":[2]}'::jsonb, 'Solution')
                """);
        long id = jdbc.queryForObject("select id from questions", Long.class);

        mockMvc.perform(get("/api/admin/questions/" + id).session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.options").value((Object) null))
                .andExpect(jsonPath("$.media", hasSize(0)));
    }

    @Test
    void anUnknownIdReturns404WithQuestionNotFound() throws Exception {
        mockMvc.perform(get("/api/admin/questions/999999").session(admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Question not found"));
    }

    @Test
    void aPageBelowOneReturns400() throws Exception {
        mockMvc.perform(get("/api/admin/questions?page=0").session(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Page must be 1 or more"));
    }

    @Test
    void aNonNumericYearReturns400() throws Exception {
        mockMvc.perform(get("/api/admin/questions?year=abc").session(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void aStudentSessionGets403() throws Exception {
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('STUDENT', "
                + "'student@list.test', ?, 'Student')", new BCryptPasswordEncoder().encode(PASSWORD));

        mockMvc.perform(get("/api/admin/questions").session(signIn("student@list.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void withoutASessionTheListIsRefused() throws Exception {
        mockMvc.perform(get("/api/admin/questions")).andExpect(status().isUnauthorized());
    }

    private void insertMany(String subject, String chapter, int howMany) {
        for (int number = 1; number <= howMany; number++) {
            insertQuestion(subject + "-" + chapter + "-" + number, "v1", subject, chapter, number,
                    "2026-01-01T00:00:00Z");
        }
    }

    private void insertQuestion(String id, String version, String subject, String chapter, int number,
            String importedAt) {
        jdbc.update("""
                insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                    difficulty, type, stem, options, answer, solution, status, imported_at)
                values (?, ?, 'JEE Advanced', 2024, 1, ?, ?, ?, 'topic', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution', 'approved',
                    ?::timestamptz)
                """, id, version, number, subject, chapter, importedAt);
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }
}
