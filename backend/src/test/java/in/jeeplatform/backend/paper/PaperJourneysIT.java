package in.jeeplatform.backend.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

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

/**
 * Test papers end to end on a real database: a fixture paper with one section of every question type is built
 * from its marking-scheme file, and chapter tests are requested with plenty of questions and with too few.
 */
@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class PaperJourneysIT {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String STUDENT_EMAIL = "student@paper-journeys.test";
    private static final String ADMIN_EMAIL = "admin@paper-journeys.test";
    private static final String FIXTURE_TITLE = "JEE Main 2031 Paper 1";
    private static final Path FIXTURE_BANK = Path.of("src", "test", "resources", "paper-fixtures");
    // Question types in the fixture paper, in the order of its numbered questions.
    private static final List<String> FIXTURE_TYPES = List.of("single", "single", "multiple", "multiple",
            "numerical", "numerical");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PaperBuildService paperBuildService;

    private MockHttpSession student;

    @BeforeEach
    void prepare() throws Exception {
        clean();
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', ?, 'x', "
                + "'Paper Admin')", ADMIN_EMAIL);
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('STUDENT', ?, ?, "
                + "'Student')", STUDENT_EMAIL, new BCryptPasswordEncoder().encode(PASSWORD));
        student = (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + STUDENT_EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }

    // Other classes share this database; tests and questions left here would block their deletes.
    @AfterEach
    void clean() {
        jdbc.update("delete from tests");
        jdbc.update("delete from questions");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email in (?, ?)", STUDENT_EMAIL, ADMIN_EMAIL);
    }

    @Test
    void theFixturePaperIsBuiltWithTheSectionsOrderAndMarksOfItsSchemeFile() {
        insertFixturePaperQuestions();

        PaperBuildSummary summary = paperBuildService.buildAll(FIXTURE_BANK);

        assertThat(summary.built()).isEqualTo(1);
        assertThat(summary.problems()).isEmpty();
        Map<String, Object> test = jdbc.queryForMap("select * from tests where title = ?", FIXTURE_TITLE);
        assertThat(test.get("kind")).isEqualTo("FULL_PAPER");
        assertThat(test.get("exam_pattern")).isEqualTo("MAIN");
        assertThat(test.get("duration_minutes")).isEqualTo(PaperBuildService.DURATION_MINUTES);

        List<Map<String, Object>> sections = jdbc.queryForList("""
                select s.subject, s.name, s.marking_scheme::text as scheme,
                       (select count(*) from test_questions q where q.test_section_id = s.id) as questions
                from test_sections s order by s.position
                """);
        assertThat(sections).extracting(section -> section.get("name"))
                .containsExactly("Physics Section 1", "Physics Section 2", "Physics Section 3");
        assertThat(sections).extracting(section -> section.get("questions")).containsExactly(2L, 2L, 2L);
        assertThat((String) sections.get(0).get("scheme")).contains("\"type\": \"single\"", "\"correct\": 4",
                "\"wrong\": -1");
        assertThat((String) sections.get(1).get("scheme")).contains("\"type\": \"multiple\"", "\"wrong\": -2",
                "\"chosen_correct\": 3", "\"marks\": 3", "\"chosen_correct\": 2", "\"marks\": 2");
        assertThat((String) sections.get(2).get("scheme")).contains("\"type\": \"numerical\"", "\"wrong\": 0",
                "\"integer\": true");
    }

    @Test
    void theFixturePaperKeepsQuestionsInPrintedOrderAndEachSectionHoldsItsOwnType() {
        insertFixturePaperQuestions();

        paperBuildService.buildAll(FIXTURE_BANK);

        List<Map<String, Object>> placed = jdbc.queryForList("""
                select s.name as section, cq.question_id, cq.type
                from test_questions q join test_sections s on s.id = q.test_section_id
                join questions cq on cq.id = q.question_row_id
                order by s.position, q.position
                """);
        assertThat(placed).extracting(row -> row.get("question_id")).containsExactly(
                "main-2031-p1-phy-01", "main-2031-p1-phy-02", "main-2031-p1-phy-03",
                "main-2031-p1-phy-04", "main-2031-p1-phy-05", "main-2031-p1-phy-06");
        assertThat(placed).extracting(row -> row.get("type")).containsExactlyElementsOf(FIXTURE_TYPES);
    }

    @Test
    void aFixturePaperMissingAnApprovedQuestionIsNotBuiltAndTheGapIsNamed() {
        insertFixturePaperQuestions();
        jdbc.update("update questions set status = 'draft' where question_id = 'main-2031-p1-phy-06'");

        PaperBuildSummary summary = paperBuildService.buildAll(FIXTURE_BANK);

        assertThat(summary.built()).isZero();
        assertThat(summary.problems()).containsExactly("2031 Paper 1 is missing 1 approved question");
    }

    @Test
    void aChapterTestWithPlentyOfQuestionsIsCreatedWithTheRequestedCount() throws Exception {
        insertChapterQuestions("kinematics", 25);

        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(chapterRequest("[\"kinematics\"]", 20)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("CHAPTER"))
                .andExpect(jsonPath("$.questionCount").value(20))
                .andExpect(jsonPath("$.durationMinutes").value(40));

        assertThat(jdbc.queryForObject("select count(*) from test_questions", Integer.class)).isEqualTo(20);
    }

    @Test
    void aChapterTestWithTooFewQuestionsShowsTheExactErrorAndStoresNothing() throws Exception {
        insertChapterQuestions("kinematics", 4);
        insertChapterQuestions("optics", 3);

        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(chapterRequest("[\"kinematics\",\"optics\"]", 10)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Only 7 questions are available for these chapters"));

        assertThat(jdbc.queryForObject("select count(*) from tests", Integer.class)).isZero();
    }

    @Test
    void draftQuestionsDoNotCountTowardsAChapterTest() throws Exception {
        insertChapterQuestions("kinematics", 8);
        jdbc.update("update questions set status = 'draft' where number > 5");

        mockMvc.perform(post("/api/tests/chapter").session(student).contentType(MediaType.APPLICATION_JSON)
                        .content(chapterRequest("[\"kinematics\"]", 10)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Only 5 questions are available for these chapters"));
    }

    private String chapterRequest(String chapters, int count) {
        return "{\"subject\":\"Physics\",\"chapters\":" + chapters + ",\"questionCount\":" + count
                + ",\"pattern\":\"MAIN\"}";
    }

    private void insertFixturePaperQuestions() {
        for (int number = 1; number <= FIXTURE_TYPES.size(); number++) {
            String type = FIXTURE_TYPES.get(number - 1);
            jdbc.update("""
                    insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                        difficulty, type, stem, options, answer, solution, status)
                    values (?, 'v1', 'JEE Main', 2031, 1, ?, 'Physics', 'chapter', 'topic', 'easy', ?, 'Stem',
                        '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution', 'approved')
                    """, "main-2031-p1-phy-%02d".formatted(number), number, type);
        }
    }

    private void insertChapterQuestions(String chapter, int howMany) {
        for (int number = 1; number <= howMany; number++) {
            jdbc.update("""
                    insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                        difficulty, type, stem, options, answer, solution, status)
                    values (?, 'v1', 'JEE Main', 2024, 1, ?, 'Physics', ?, 'topic', 'easy', 'single', 'Stem',
                        '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution', 'approved')
                    """, chapter + "-" + number, number, chapter);
        }
    }
}
