package in.jeeplatform.backend.paper;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class ChapterTestControllerTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession student;

    @BeforeEach
    void prepare() throws Exception {
        clean();
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('STUDENT', "
                + "'student@chapter.test', ?, 'Student')", new BCryptPasswordEncoder().encode(PASSWORD));
        student = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@chapter.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }

    // Other classes share this database and delete questions and student accounts; the tests left here would
    // block those deletes through test_questions and tests.created_by.
    @AfterEach
    void clean() {
        jdbc.update("delete from tests");
        jdbc.update("delete from questions");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email = 'student@chapter.test'");
    }

    @Test
    void twentyQuestionsFromFortyApprovedGiveAFortyMinuteTestWithDistinctQuestions() throws Exception {
        insertQuestions("kinematics", 40, "approved");

        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"kinematics\"]", 20, "MAIN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durationMinutes").value(40))
                .andExpect(jsonPath("$.questionCount").value(20))
                .andExpect(jsonPath("$.kind").value("CHAPTER"));

        org.junit.jupiter.api.Assertions.assertEquals(20, jdbc.queryForObject(
                "select count(distinct question_row_id) from test_questions", Integer.class));
        org.junit.jupiter.api.Assertions.assertEquals(40, jdbc.queryForObject(
                "select duration_minutes from tests", Integer.class));
    }

    @Test
    void theMixIsThirtyFiftyTwentyPercentWhenEveryDifficultyHasEnough() throws Exception {
        insertQuestions("kinematics", 40, "approved");
        jdbc.update("update questions set difficulty = 'medium' where number > 10 and number <= 30");
        jdbc.update("update questions set difficulty = 'hard' where number > 30");

        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                .content(body("[\"kinematics\"]", 20, "ADVANCED"))).andExpect(status().isCreated());

        org.junit.jupiter.api.Assertions.assertEquals(6, countByDifficulty("easy"));
        org.junit.jupiter.api.Assertions.assertEquals(10, countByDifficulty("medium"));
        org.junit.jupiter.api.Assertions.assertEquals(4, countByDifficulty("hard"));
    }

    @Test
    void onlySixApprovedQuestionsForTenReturns422WithTheCount() throws Exception {
        insertQuestions("kinematics", 6, "approved");
        insertQuestions("optics", 10, "draft");

        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"kinematics\", \"optics\"]", 10, "MAIN")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Only 6 questions are available for these chapters"));
    }

    @Test
    void sectionsFollowQuestionTypesAndStoreTheirMarkingScheme() throws Exception {
        insertQuestions("kinematics", 12, "approved");
        jdbc.update("update questions set type = 'numerical', options = null where number > 10");

        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"kinematics\"]", 10, "MAIN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sections[0].name").value("Single correct"))
                .andExpect(jsonPath("$.sections[0].markingScheme.correct").value(4))
                .andExpect(jsonPath("$.sections[0].markingScheme.wrong").value(-1));
    }

    @Test
    void sixChaptersReturn400() throws Exception {
        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\"]", 10, "MAIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choose 1 to 5 chapters"));
    }

    @Test
    void anUnsupportedQuestionCountReturn400() throws Exception {
        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"kinematics\"]", 15, "MAIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Question count must be 10, 20 or 30"));
    }

    @Test
    void anUnknownPatternReturns400() throws Exception {
        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(body("[\"kinematics\"]", 10, "OTHER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void withoutASessionTheRequestIsRefused() throws Exception {
        mockMvc.perform(post("/api/tests/chapter").contentType(MediaType.APPLICATION_JSON)
                .content(body("[\"kinematics\"]", 10, "MAIN"))).andExpect(status().isUnauthorized());
    }

    @Test
    void aMissingChapterListReturns400() throws Exception {
        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Physics\",\"chapters\":[],\"questionCount\":10,\"pattern\":\"MAIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    private int countByDifficulty(String difficulty) {
        return jdbc.queryForObject("""
                select count(*) from test_questions tq join questions q on q.id = tq.question_row_id
                where q.difficulty = ?
                """, Integer.class, difficulty);
    }

    private String body(String chapters, int count, String pattern) {
        return "{\"subject\":\"Physics\",\"chapters\":" + chapters + ",\"questionCount\":" + count
                + ",\"pattern\":\"" + pattern + "\"}";
    }

    private void insertQuestions(String chapter, int howMany, String status) {
        for (int number = 1; number <= howMany; number++) {
            jdbc.update("""
                    insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                        difficulty, type, stem, options, answer, solution, status)
                    values (?, 'v1', 'JEE Main', 2024, 1, ?, 'Physics', ?, 'topic', 'easy', 'single', 'Stem',
                        '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution', ?)
                    """, chapter + "-" + status + "-" + number, number, chapter, status);
        }
    }
}
