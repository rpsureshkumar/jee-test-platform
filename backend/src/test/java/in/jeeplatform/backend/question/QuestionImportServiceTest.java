package in.jeeplatform.backend.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import in.jeeplatform.backend.paper.PaperBuildService;
import in.jeeplatform.backend.paper.PaperBuildSummary;
import in.jeeplatform.backend.scoring.RescoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestionImportServiceTest {

    @TempDir
    Path bank;

    private QuestionRepository repository;
    private PaperBuildService paperBuildService;
    private QuestionImportService service;

    @BeforeEach
    void setUp() throws IOException {
        repository = mock(QuestionRepository.class);
        paperBuildService = mock(PaperBuildService.class);
        when(paperBuildService.buildAll(any())).thenReturn(PaperBuildSummary.none());
        service = new QuestionImportService(new QuestionBankProperties(bank.toString(), false),
                new QuestionFileParser(), repository, paperBuildService, mock(RescoreService.class));
        Files.createDirectories(bank.resolve("templates"));
        Files.writeString(bank.resolve("templates/syllabus-chapters.yaml"), """
                Physics:
                  kinematics: [projectile-motion]
                """);
    }

    @Test
    void threeApprovedAndTwoDraftFilesImportThreeAndReportTwoAsNotApproved() throws IOException {
        write("a1", "approved", "[2]");
        write("a2", "published", "[3]");
        write("a3", "approved", "[4]");
        write("d1", "draft", "[5]");
        write("d2", "draft", "[6]");

        QuestionImportSummary summary = service.importAll();

        assertThat(summary.imported()).isEqualTo(3);
        assertThat(summary.skipped()).isEqualTo(2);
        assertThat(summary.failed()).isZero();
        assertThat(summary.skippedFiles()).extracting(ImportIssue::file)
                .containsExactly("physics/kinematics/d1.yaml", "physics/kinematics/d2.yaml");
    }

    @Test
    void anAnswerThatDoesNotMatchItsTypeFailsWhileTheOtherFilesStillImport() throws IOException {
        write("good", "approved", "[2]");
        write("bad", "approved", "[[A]]");
        write("worse", "approved", "[1.5]");

        QuestionImportSummary summary = service.importAll();

        assertThat(summary.imported()).isEqualTo(1);
        assertThat(summary.failures()).contains(
                new ImportIssue("physics/kinematics/bad.yaml", "answer does not match type numerical"),
                new ImportIssue("physics/kinematics/worse.yaml", "answer does not match type numerical"));
    }

    @Test
    void aFileWhoseContentMatchesTheCurrentVersionIsUnchanged() throws IOException {
        write("a1", "approved", "[2]");
        when(repository.findCurrentVersion(anyString())).thenReturn(sha256Of("a1"));

        QuestionImportSummary summary = service.importAll();

        assertThat(summary.unchanged()).isEqualTo(1);
        assertThat(summary.imported()).isZero();
        verify(repository, never()).save(any(), anyString());
    }

    @Test
    void aFileWithADifferentContentHashIsSavedAsANewVersion() throws IOException {
        write("a1", "approved", "[2]");
        when(repository.findCurrentVersion(anyString())).thenReturn("older-hash");

        assertThat(service.importAll().imported()).isEqualTo(1);
    }

    @Test
    void twoFilesWithTheSameIdAreReportedInsteadOfOverwritingEachOther() throws IOException {
        write("a1", "approved", "[2]");
        Files.writeString(bank.resolve("physics/kinematics/copy.yaml"), content("a1", "approved", "[3]"));

        QuestionImportSummary summary = service.importAll();

        assertThat(summary.imported()).isEqualTo(1);
        assertThat(summary.failures()).hasSize(1);
        assertThat(summary.failures().get(0).reason()).contains("used by another file");
    }

    @Test
    void thePaperBuildResultIsPartOfTheImportSummary() {
        PaperBuildSummary papers = new PaperBuildSummary(0, 0, java.util.List.of("2024 Paper 1 is missing 1 approved question"));
        when(paperBuildService.buildAll(any())).thenReturn(papers);

        assertThat(service.importAll().papers().problems())
                .containsExactly("2024 Paper 1 is missing 1 approved question");
    }

    @Test
    void aMissingQuestionBankIsReportedAsFailedWithoutThrowing() {
        QuestionImportService missing = new QuestionImportService(
                new QuestionBankProperties(bank.resolve("nowhere").toString(), false), new QuestionFileParser(),
                repository, paperBuildService, mock(RescoreService.class));

        assertThat(missing.importAll().failed()).isEqualTo(1);
    }

    @Test
    void invalidYamlFailsOnlyThatFile() throws IOException {
        write("a1", "approved", "[2]");
        Files.writeString(bank.resolve("physics/kinematics/broken.yaml"), "id: [unclosed");

        QuestionImportSummary summary = service.importAll();

        assertThat(summary.imported()).isEqualTo(1);
        assertThat(summary.failures()).containsExactly(
                new ImportIssue("physics/kinematics/broken.yaml", "file is not valid YAML"));
    }

    @Test
    void aNumericalAnswerGivenOnlyAsARangeImports() throws IOException {
        writeRange("ranged", "{min: 26, max: 33}");

        QuestionImportSummary summary = service.importAll();

        assertThat(summary.imported()).isEqualTo(1);
        assertThat(summary.failed()).isZero();
    }

    @Test
    void aNumericalAnswerWithNeitherValuesNorARangeFails() throws IOException {
        writeRange("empty", "null");

        QuestionImportSummary summary = service.importAll();

        assertThat(summary.failures()).containsExactly(
                new ImportIssue("physics/kinematics/empty.yaml", "answer does not match type numerical"));
    }

    private void writeRange(String id, String range) throws IOException {
        Path file = bank.resolve("physics/kinematics/" + id + ".yaml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, content(id, "approved", "[]").replace("  integer: true",
                "  range: " + range + "\n  integer: false"));
    }

    private String sha256Of(String id) throws IOException {
        byte[] bytes = Files.readAllBytes(bank.resolve("physics/kinematics/" + id + ".yaml"));
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }

    private void write(String id, String status, String accepted) throws IOException {
        Path file = bank.resolve("physics/kinematics/" + id + ".yaml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, content(id, status, accepted));
    }

    private String content(String id, String status, String accepted) {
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
                answer:
                  accepted: %s
                  integer: true
                solution: Worked out.
                """.formatted(id, status, accepted);
    }
}
