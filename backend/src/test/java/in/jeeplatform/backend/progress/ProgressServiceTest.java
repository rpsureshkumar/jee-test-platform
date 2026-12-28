package in.jeeplatform.backend.progress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import in.jeeplatform.backend.progress.ProgressRepository.AttemptTotal;
import in.jeeplatform.backend.progress.ProgressRepository.ChapterTally;
import in.jeeplatform.backend.progress.ProgressRepository.SubjectTotal;
import in.jeeplatform.backend.student.StudentNotFoundException;
import org.junit.jupiter.api.Test;

class ProgressServiceTest {

    private final ProgressRepository repository = mock(ProgressRepository.class);
    private final ProgressService service = new ProgressService(repository);

    @Test
    void chaptersWithFewerThanFiveQuestionsSeenAreLeftOut() {
        List<WeakChapter> weak = service.pickWeakChapters(List.of(
                new ChapterTally("Physics", "Optics", 3, 0), new ChapterTally("Physics", "Heat", 5, 4)));

        assertThat(weak).extracting(WeakChapter::chapter).containsExactly("Heat");
    }

    @Test
    void onlyTheFiveLowestChaptersAreListedLowestFirst() {
        List<ChapterTally> tallies = List.of(
                new ChapterTally("Physics", "A", 10, 9), new ChapterTally("Physics", "B", 10, 1),
                new ChapterTally("Physics", "C", 10, 5), new ChapterTally("Physics", "D", 10, 3),
                new ChapterTally("Physics", "E", 10, 7), new ChapterTally("Physics", "F", 10, 2),
                new ChapterTally("Physics", "G", 10, 4));

        assertThat(service.pickWeakChapters(tallies)).extracting(WeakChapter::chapter)
                .containsExactly("B", "F", "D", "G", "C");
    }

    @Test
    void scorePointsCarryPercentagesForTheTotalAndEachSubject() {
        when(repository.findAttemptTotals(7L)).thenReturn(List.of(new AttemptTotal(1, 2, "Mock",
                Instant.parse("2026-01-01T00:00:00Z"), new BigDecimal("30"), new BigDecimal("120"))));
        when(repository.findSubjectTotals(7L)).thenReturn(List.of(
                new SubjectTotal(1, "Physics", new BigDecimal("10"), new BigDecimal("40"))));

        List<ScorePoint> points = service.buildScorePoints(7L);

        assertThat(points).hasSize(1);
        assertThat(points.get(0).percentage()).isEqualByComparingTo("25");
        assertThat(points.get(0).subjects().get(0).percentage()).isEqualByComparingTo("25");
    }

    @Test
    void anUnknownStudentIsNotFound() {
        when(repository.studentExists(9L)).thenReturn(false);

        assertThatThrownBy(() -> service.findProgress(9L)).isInstanceOf(StudentNotFoundException.class);
    }

    @Test
    void aStudentWithoutAttemptsGetsEmptyResults() {
        when(repository.studentExists(3L)).thenReturn(true);
        when(repository.findLatestAttemptIds(3L, 10)).thenReturn(List.of());

        ProgressResponse response = service.findProgress(3L);

        assertThat(response.scorePoints()).isEmpty();
        assertThat(response.weakChapters()).isEmpty();
        assertThat(response.attemptsConsidered()).isZero();
    }
}
