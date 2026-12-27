package in.jeeplatform.backend.paper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import in.jeeplatform.backend.PostgresTestConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "app.question-bank.import-on-startup=false")
@Import(PostgresTestConfiguration.class)
class PaperBuildServiceTest {

    private static final Path OFFICIAL_SCHEME = Path.of("..", "question-bank", "papers", "jee-advanced", "2024",
            "paper-1", "marking-scheme.yaml");
    private static final Map<String, String> SUBJECT_CODES = Map.of("Mathematics", "mat", "Physics", "phy",
            "Chemistry", "che");
    private static final int QUESTIONS_PER_SUBJECT = 17;

    @TempDir
    Path bank;

    @Autowired
    private PaperBuildService service;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() throws IOException {
        clean();
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', "
                + "'paper-admin@build.test', 'x', 'Paper Admin')");
        Path paperFolder = Files.createDirectories(bank.resolve("papers/jee-advanced/2024/paper-1"));
        Files.copy(OFFICIAL_SCHEME, paperFolder.resolve("marking-scheme.yaml"));
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from tests");
        jdbc.update("delete from questions where question_id like 'adv-2024-p1-%'");
        jdbc.update("delete from accounts where email = 'paper-admin@build.test'");
    }

    @Test
    void aPaperWithEveryQuestionApprovedGetsTheOfficialSectionsOrderAndMarks() {
        insertPaperQuestions(0);

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.built()).isEqualTo(1);
        assertThat(summary.problems()).isEmpty();
        Map<String, Object> test = jdbc.queryForMap("select * from tests where title = 'JEE Advanced 2024 Paper 1'");
        assertThat(test.get("kind")).isEqualTo("FULL_PAPER");
        assertThat(test.get("exam_pattern")).isEqualTo("ADVANCED");
        assertThat(test.get("duration_minutes")).isEqualTo(180);
        List<Map<String, Object>> sections = jdbc.queryForList("""
                select s.subject, s.name, s.position, s.marking_scheme::text as scheme,
                       (select count(*) from test_questions q where q.test_section_id = s.id) as questions
                from test_sections s order by s.position
                """);
        assertThat(sections).hasSize(12);
        assertThat(sections.stream().map(section -> section.get("subject")).distinct().toList())
                .containsExactly("Mathematics", "Physics", "Chemistry");
        assertThat(sections.subList(0, 4)).extracting(section -> section.get("questions"))
                .containsExactly(4L, 3L, 6L, 4L);
        assertThat(sections.get(0).get("name")).isEqualTo("Mathematics Section 1");
        assertThat((String) sections.get(0).get("scheme")).contains("\"correct\": 3", "\"wrong\": -1");
        assertThat((String) sections.get(1).get("scheme")).contains("\"correct\": 4", "\"wrong\": -2",
                "\"chosen_correct\": 3", "\"marks\": 3");
        assertThat((String) sections.get(2).get("scheme")).contains("\"wrong\": 0", "\"type\": \"numerical\"");
    }

    @Test
    void questionsFollowTheirNumberInsideTheSections() {
        insertPaperQuestions(0);

        service.buildAll(bank);

        List<String> physicsSectionOne = sectionQuestionIds("Physics Section 1");
        List<String> physicsSectionTwo = sectionQuestionIds("Physics Section 2");

        assertThat(physicsSectionOne).containsExactly("adv-2024-p1-phy-01", "adv-2024-p1-phy-02",
                "adv-2024-p1-phy-03", "adv-2024-p1-phy-04");
        assertThat(physicsSectionTwo).containsExactly("adv-2024-p1-phy-05", "adv-2024-p1-phy-06",
                "adv-2024-p1-phy-07");
    }

    @Test
    void aPaperWithOneQuestionNotApprovedIsNotBuiltAndTheSummaryNamesTheGap() {
        insertPaperQuestions(1);

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.built()).isZero();
        assertThat(summary.problems()).containsExactly("2024 Paper 1 is missing 1 approved question");
        assertThat(jdbc.queryForObject("select count(*) from tests", Integer.class)).isZero();
    }

    @Test
    void aDraftQuestionCountsAsMissingAndSeveralGapsUsePlural() {
        insertPaperQuestions(0);
        jdbc.update("update questions set status = 'draft' where question_id in "
                + "('adv-2024-p1-phy-01', 'adv-2024-p1-che-17')");

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.problems()).containsExactly("2024 Paper 1 is missing 2 approved questions");
    }

    @Test
    void buildingAgainLeavesAnExistingPaperAlone() {
        insertPaperQuestions(0);
        service.buildAll(bank);

        PaperBuildSummary second = service.buildAll(bank);

        assertThat(second.built()).isZero();
        assertThat(second.unchanged()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from tests", Integer.class)).isEqualTo(1);
    }

    @Test
    void aSchemeFileThatCannotBeReadIsReportedAndOtherPapersStillBuild() throws IOException {
        insertPaperQuestions(0);
        Path broken = Files.createDirectories(bank.resolve("papers/jee-advanced/2024/paper-2"));
        Files.writeString(broken.resolve("marking-scheme.yaml"), "paper: adv-2024-p2\nexam: JEE Advanced\n");

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.built()).isEqualTo(1);
        assertThat(summary.problems()).hasSize(1);
        assertThat(summary.problems().get(0)).startsWith("papers/jee-advanced/2024/paper-2/marking-scheme.yaml");
    }

    @Test
    void aBankWithoutPapersBuildsNothing() throws IOException {
        Path empty = Files.createDirectory(bank.resolve("empty"));

        assertThat(service.buildAll(empty)).isEqualTo(PaperBuildSummary.none());
    }

    @Test
    void noAdminAccountMeansThePaperIsReportedNotBuilt() {
        insertPaperQuestions(0);
        jdbc.update("delete from accounts where email = 'paper-admin@build.test'");

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.built()).isZero();
        assertThat(summary.problems()).hasSize(1);
        assertThat(summary.problems().get(0)).startsWith("2024 Paper 1 is not built");
    }

    private List<String> sectionQuestionIds(String sectionName) {
        return jdbc.queryForList("""
                select cq.question_id from test_questions q join test_sections s on s.id = q.test_section_id
                join questions cq on cq.id = q.question_row_id
                where s.name = ? order by q.position
                """, String.class, sectionName);
    }

    /** Inserts every question of 2024 Paper 1 as approved, then leaves the given number of draft questions out. */
    private void insertPaperQuestions(int notApproved) {
        int remainingDrafts = notApproved;
        for (Map.Entry<String, String> subject : SUBJECT_CODES.entrySet()) {
            for (int number = 1; number <= QUESTIONS_PER_SUBJECT; number++) {
                boolean draft = remainingDrafts > 0 && subject.getKey().equals("Chemistry") && number == 1;
                if (draft) {
                    remainingDrafts--;
                    continue;
                }
                insertQuestion(subject.getKey(), subject.getValue(), number);
            }
        }
    }

    private void insertQuestion(String subject, String code, int number) {
        jdbc.update("""
                insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                    difficulty, type, stem, options, answer, solution, status)
                values (?, 'v1', 'JEE Advanced', 2024, 1, ?, ?, 'chapter', 'topic', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution', 'approved')
                """, "adv-2024-p1-%s-%02d".formatted(code, number), number, subject);
    }
}
