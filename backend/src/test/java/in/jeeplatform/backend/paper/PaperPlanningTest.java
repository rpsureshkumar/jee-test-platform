package in.jeeplatform.backend.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import in.jeeplatform.backend.paper.PaperRepository.PlannedSection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

/** Planning and reading checks that need no database; the stored result is checked in PaperBuildServiceTest. */
class PaperPlanningTest {

    private static final Path OFFICIAL_SCHEME = Path.of("..", "question-bank", "papers", "jee-advanced", "2024",
            "paper-1", "marking-scheme.yaml");
    private static final int QUESTIONS_PER_SUBJECT = 17;

    @TempDir
    Path bank;

    private PaperRepository repository;
    private PaperBuildService service;

    @BeforeEach
    void setUp() throws IOException {
        repository = mock(PaperRepository.class);
        service = new PaperBuildService(new PaperDefinitionReader(), repository);
        Path folder = Files.createDirectories(bank.resolve("papers/jee-advanced/2024/paper-1"));
        Files.copy(OFFICIAL_SCHEME, folder.resolve("marking-scheme.yaml"));
        when(repository.findFirstAdminId()).thenReturn(Optional.of(1L));
    }

    @Test
    void theReaderTakesSectionsAndPartialRulesFromTheOfficialScheme() throws IOException {
        PaperDefinition paper = new PaperDefinitionReader().read(OFFICIAL_SCHEME);

        assertThat(paper.title()).isEqualTo("JEE Advanced 2024 Paper 1");
        assertThat(paper.subjects()).containsExactly("Mathematics", "Physics", "Chemistry");
        assertThat(paper.sections()).extracting(PaperDefinition.SectionRule::questions)
                .containsExactly(4, 3, 6, 4);
        assertThat(paper.questionsPerSubject()).isEqualTo(QUESTIONS_PER_SUBJECT);
        Map<String, Object> multiple = paper.sections().get(1).scheme();
        assertThat(multiple).containsEntry("correct", 4).containsEntry("wrong", -2).containsEntry("unattempted", 0);
        assertThat((List<?>) multiple.get("partial")).hasSize(3);
        Map<?, ?> twoOfFour = (Map<?, ?>) ((List<?>) multiple.get("partial")).get(1);
        assertThat(twoOfFour.get("correct_options")).isEqualTo(List.of(3, 4));
        Map<?, ?> threeOfFour = (Map<?, ?>) ((List<?>) multiple.get("partial")).get(0);
        assertThat(threeOfFour.get("correct_options")).isEqualTo(List.of(4));
    }

    @Test
    void everyQuestionApprovedStoresTwelveSectionsInPaperOrder() {
        when(repository.findApprovedQuestionRows(any())).thenReturn(allRows(0));

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.built()).isEqualTo(1);
        ArgumentCaptor<List<PlannedSection>> captor = ArgumentCaptor.captor();
        verify(repository).insertPaper(any(), anyLong(), captor.capture());
        List<PlannedSection> sections = captor.getValue();
        assertThat(sections).extracting(PlannedSection::name).startsWith("Mathematics Section 1",
                "Mathematics Section 2", "Mathematics Section 3", "Mathematics Section 4", "Physics Section 1");
        assertThat(sections).hasSize(12);
        assertThat(sections.get(0).questionRowIds()).containsExactly(1001L, 1002L, 1003L, 1004L);
        assertThat(sections.get(2).questionRowIds()).hasSize(6);
        assertThat(sections.get(11).subject()).isEqualTo("Chemistry");
        assertThat(sections.get(11).questionRowIds()).containsExactly(3014L, 3015L, 3016L, 3017L);
    }

    @Test
    void oneMissingQuestionMeansNothingIsStoredAndTheSummarySaysSo() {
        when(repository.findApprovedQuestionRows(any())).thenReturn(allRows(1));

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.problems()).containsExactly("2024 Paper 1 is missing 1 approved question");
        verify(repository, never()).insertPaper(any(), anyLong(), any());
    }

    @Test
    void aPaperThatAlreadyExistsIsNotBuiltTwice() {
        when(repository.fullPaperExists("JEE Advanced 2024 Paper 1")).thenReturn(true);

        PaperBuildSummary summary = service.buildAll(bank);

        assertThat(summary.unchanged()).isEqualTo(1);
        verify(repository, never()).insertPaper(any(), anyLong(), any());
    }

    // Row id is 1000 * subject index + number; the last question of Chemistry is left out when asked.
    private Map<String, Map<Integer, Long>> allRows(int leaveOut) {
        Map<String, Map<Integer, Long>> rows = new HashMap<>();
        String[] subjects = {"Mathematics", "Physics", "Chemistry"};
        for (int index = 0; index < subjects.length; index++) {
            Map<Integer, Long> subjectRows = new HashMap<>();
            for (int number = 1; number <= QUESTIONS_PER_SUBJECT; number++) {
                subjectRows.put(number, 1000L * (index + 1) + number);
            }
            rows.put(subjects[index], subjectRows);
        }
        if (leaveOut > 0) {
            rows.get("Chemistry").remove(QUESTIONS_PER_SUBJECT);
        }
        return rows;
    }
}
