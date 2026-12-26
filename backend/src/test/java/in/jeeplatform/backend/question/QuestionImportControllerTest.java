package in.jeeplatform.backend.question;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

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

@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class QuestionImportControllerTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final Path BANK = createBank();

    @DynamicPropertySource
    static void bankLocation(DynamicPropertyRegistry registry) {
        registry.add("app.question-bank.path", BANK::toString);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession admin;

    @BeforeEach
    void prepare() throws Exception {
        jdbc.update("delete from questions");
        jdbc.update("delete from sign_in_failures");
        jdbc.update("delete from accounts where email in ('admin@import.test', 'student@import.test')");
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'admin@import.test', ?, 'Site Admin')", new BCryptPasswordEncoder().encode(PASSWORD));
        admin = signIn("admin@import.test");
        clearQuestionFiles();
        Files.createDirectories(BANK.resolve("templates"));
        Files.writeString(BANK.resolve("templates/syllabus-chapters.yaml"), """
                Physics:
                  kinematics: [projectile-motion]
                Chemistry:
                  atomic-structure: [bohr-model]
                Mathematics:
                  logarithms: [laws-of-logarithms]
                """);
    }

    @Test
    void threeApprovedAndTwoDraftFilesImportThreeAndReportTwoAsNotApproved() throws Exception {
        write("physics/kinematics/a1.yaml", numerical("a1", "approved", "[2]"));
        write("physics/kinematics/a2.yaml", numerical("a2", "published", "[3]"));
        write("physics/kinematics/a3.yaml", numerical("a3", "approved", "[4]"));
        write("physics/kinematics/d1.yaml", numerical("d1", "draft", "[5]"));
        write("physics/kinematics/d2.yaml", numerical("d2", "checked", "[6]"));

        mockMvc.perform(post("/api/admin/questions/import").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(3))
                .andExpect(jsonPath("$.skipped").value(2))
                .andExpect(jsonPath("$.failed").value(0))
                .andExpect(jsonPath("$.skippedFiles", hasSize(2)))
                .andExpect(jsonPath("$.skippedFiles[0].file").value("physics/kinematics/d1.yaml"));

        assertThat(jdbc.queryForObject("select count(*) from questions", Integer.class)).isEqualTo(3);
    }

    @Test
    void aFileWithAnAnswerThatDoesNotFitItsTypeFailsAndTheOthersStillImport() throws Exception {
        write("physics/kinematics/good.yaml", numerical("good", "approved", "[2]"));
        write("physics/kinematics/bad.yaml", numerical("bad", "approved", "[[A]]"));

        mockMvc.perform(post("/api/admin/questions/import").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(1))
                .andExpect(jsonPath("$.failed").value(1))
                .andExpect(jsonPath("$.failures[0].file").value("physics/kinematics/bad.yaml"))
                .andExpect(jsonPath("$.failures[0].reason").value("answer does not match type numerical"));
    }

    @Test
    void aChapterOutsideTheChapterListFails() throws Exception {
        write("physics/kinematics/odd.yaml",
                numerical("odd", "approved", "[2]").replace("chapter: kinematics", "chapter: made-up"));

        mockMvc.perform(post("/api/admin/questions/import").session(admin))
                .andExpect(jsonPath("$.failures[0].reason").value("chapter made-up is not in the chapter list for Physics"));
    }

    @Test
    void anUnchangedFileIsSkippedAndAChangedFileAddsANewVersion() throws Exception {
        write("physics/kinematics/a1.yaml", numerical("a1", "approved", "[2]"));
        mockMvc.perform(post("/api/admin/questions/import").session(admin))
                .andExpect(jsonPath("$.imported").value(1));

        mockMvc.perform(post("/api/admin/questions/import").session(admin))
                .andExpect(jsonPath("$.imported").value(0))
                .andExpect(jsonPath("$.unchanged").value(1));

        write("physics/kinematics/a1.yaml", numerical("a1", "approved", "[7]"));
        mockMvc.perform(post("/api/admin/questions/import").session(admin))
                .andExpect(jsonPath("$.imported").value(1))
                .andExpect(jsonPath("$.unchanged").value(0));

        assertThat(jdbc.queryForObject("select count(*) from questions where question_id = 'a1'", Integer.class))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("select answer->'accepted'->>0 from current_questions where question_id = 'a1'",
                String.class)).isEqualTo("7");
    }

    @Test
    void aSingleChoiceQuestionIsStoredWithItsOptions() throws Exception {
        write("chemistry/atomic-structure/c1.yaml", """
                id: c1
                subject: Chemistry
                chapter: atomic-structure
                topic: bohr-model
                type: single
                difficulty: easy
                status: approved
                source: {exam: JEE Advanced, year: 2024, paper: 1, question_number: 3}
                stem: Which one?
                options:
                  - {key: A, text: first}
                  - {key: B, text: second}
                answer:
                  accepted: [[B]]
                solution: Because.
                """);

        mockMvc.perform(post("/api/admin/questions/import").session(admin)).andExpect(jsonPath("$.imported").value(1));

        assertThat(jdbc.queryForObject("select options->1->>'text' from questions where question_id = 'c1'",
                String.class)).isEqualTo("second");
    }

    @Test
    void aSingleChoiceAnswerThatIsNotAnOptionFails() throws Exception {
        write("chemistry/atomic-structure/c2.yaml", """
                id: c2
                subject: Chemistry
                chapter: atomic-structure
                topic: bohr-model
                type: single
                difficulty: easy
                status: approved
                source: {exam: JEE Advanced, year: 2024, paper: 1, question_number: 3}
                stem: Which one?
                options:
                  - {key: A, text: first}
                  - {key: B, text: second}
                answer:
                  accepted: [[C]]
                solution: Because.
                """);

        mockMvc.perform(post("/api/admin/questions/import").session(admin))
                .andExpect(jsonPath("$.failures[0].reason").value("answer does not match type single"));
    }

    @Test
    void aStudentCannotRunTheImport() throws Exception {
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('STUDENT', "
                + "'student@import.test', ?, 'Student')", new BCryptPasswordEncoder().encode(PASSWORD));

        mockMvc.perform(post("/api/admin/questions/import").session(signIn("student@import.test")))
                .andExpect(status().isForbidden());
    }

    @Test
    void importingWithoutSigningInIsRefused() throws Exception {
        mockMvc.perform(post("/api/admin/questions/import")).andExpect(status().isUnauthorized());
    }

    private static String numerical(String id, String status, String accepted) {
        return """
                id: %s
                subject: Physics
                chapter: kinematics
                topic: projectile-motion
                type: numerical
                difficulty: medium
                status: %s
                source: {exam: JEE Advanced, year: 2024, paper: 2, question_number: 9}
                stem: A ball is thrown.
                media: []
                answer:
                  accepted: %s
                  range: null
                  integer: true
                solution: Worked out.
                """.formatted(id, status, accepted);
    }

    private static void write(String relativePath, String content) throws IOException {
        Path file = BANK.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static void clearQuestionFiles() throws IOException {
        try (Stream<Path> paths = Files.walk(BANK)) {
            paths.sorted(Comparator.reverseOrder()).filter(path -> !path.equals(BANK)).forEach(path -> path.toFile().delete());
        }
    }

    private static Path createBank() {
        try {
            return Files.createTempDirectory("question-bank-test");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private MockHttpSession signIn(String email) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/api/auth/sign-in").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn().getRequest().getSession(false);
    }
}
