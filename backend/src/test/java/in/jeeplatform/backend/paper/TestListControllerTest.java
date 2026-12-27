package in.jeeplatform.backend.paper;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class TestListControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String STUDENT_EMAIL = "student@tests.test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        clean();
        String hash = new BCryptPasswordEncoder().encode(PASSWORD);
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@tests.test', ?, 'Admin')", hash);
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('STUDENT', ?, ?, "
                + "'Student')", STUDENT_EMAIL, hash);
        long adminId = jdbc.queryForObject("select id from accounts where email = 'admin@tests.test'", Long.class);
        insertTest(adminId, "FULL_PAPER", "JEE Advanced 2024 Paper 1");
        insertTest(adminId, "CHAPTER", "Kinematics drill");
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from tests");
        jdbc.update("delete from questions where question_id like 'tests-list-%'");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email in ('admin@tests.test', ?)", STUDENT_EMAIL);
    }

    @Test
    void aStudentSeesFullPapersWithSectionsDurationAndMarks() throws Exception {
        mockMvc.perform(get("/api/tests?kind=FULL_PAPER").session(signIn(STUDENT_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("JEE Advanced 2024 Paper 1"))
                .andExpect(jsonPath("$[0].kind").value("FULL_PAPER"))
                .andExpect(jsonPath("$[0].durationMinutes").value(180))
                .andExpect(jsonPath("$[0].questionCount").value(4))
                .andExpect(jsonPath("$[0].totalMarks").value(12.0))
                .andExpect(jsonPath("$[0].sections", hasSize(1)))
                .andExpect(jsonPath("$[0].sections[0].subject").value("Physics"))
                .andExpect(jsonPath("$[0].sections[0].maxMarks").value(12.0))
                .andExpect(jsonPath("$[0].sections[0].markingScheme.wrong").value(-1));
    }

    @Test
    void theKindFilterKeepsChapterTestsOutOfTheFullPaperList() throws Exception {
        mockMvc.perform(get("/api/tests?kind=CHAPTER").session(signIn(STUDENT_EMAIL)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Kinematics drill"));
    }

    @Test
    void anUnknownKindReturns400() throws Exception {
        mockMvc.perform(get("/api/tests?kind=MOCK").session(signIn(STUDENT_EMAIL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void withoutASessionTheListIsRefused() throws Exception {
        mockMvc.perform(get("/api/tests?kind=FULL_PAPER"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    private void insertTest(long adminId, String kind, String title) {
        Long testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values (?, 'ADVANCED', ?, 180, ?) returning id
                """, Long.class, kind, title, adminId);
        Long sectionId = jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, 'Physics', 'Physics Section 1', 1,
                    '{"correct":3,"wrong":-1,"unattempted":0}'::jsonb) returning id
                """, Long.class, testId);
        for (int position = 1; position <= 4; position++) {
            Long questionRowId = jdbc.queryForObject("""
                    insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                        options, answer, solution, status)
                    values (?, 'v1', 'JEE Advanced', 'Physics', 'c', 't', 'easy', 'single', 'Stem',
                        '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution', 'approved')
                    returning id
                    """, Long.class, "tests-list-" + title.hashCode() + "-" + position);
            jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, ?, ?)",
                    sectionId, position, questionRowId);
        }
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }
}
