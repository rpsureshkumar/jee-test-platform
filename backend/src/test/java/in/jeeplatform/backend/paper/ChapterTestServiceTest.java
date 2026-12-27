package in.jeeplatform.backend.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChapterTestServiceTest {

    private final ChapterTestRepository repository = mock(ChapterTestRepository.class);
    private final RecentAttemptQuestions recent = mock(RecentAttemptQuestions.class);
    private final ChapterTestService service = new ChapterTestService(repository, recent, new Random(7));

    private static ChapterTestRequest request(int count) {
        return new ChapterTestRequest("Physics", List.of("kinematics"), count, ExamPattern.MAIN);
    }

    private static List<QuestionCandidate> pool(int easy, int medium, int hard) {
        List<QuestionCandidate> candidates = new ArrayList<>();
        long id = 1;
        for (int index = 0; index < easy; index++, id++) {
            candidates.add(new QuestionCandidate(id, "q" + id, "easy", "single"));
        }
        for (int index = 0; index < medium; index++, id++) {
            candidates.add(new QuestionCandidate(id, "q" + id, "medium", "single"));
        }
        for (int index = 0; index < hard; index++, id++) {
            candidates.add(new QuestionCandidate(id, "q" + id, "hard", "single"));
        }
        return candidates;
    }

    private List<Long> storedRowIds() {
        ArgumentCaptor<Long> rowIds = ArgumentCaptor.forClass(Long.class);
        verify(repository, org.mockito.Mockito.atLeastOnce()).insertQuestion(anyLong(), anyInt(), rowIds.capture());
        return rowIds.getAllValues();
    }

    private void stubStorage(List<QuestionCandidate> candidates) {
        when(repository.findApprovedQuestions(eq("Physics"), any())).thenReturn(candidates);
        when(repository.insertTest(any(), any(), anyInt(), anyLong())).thenReturn(1L);
        when(repository.insertSection(anyLong(), any(), any(), anyInt(), any())).thenReturn(5L);
        when(recent.questionIdsInLastAttempts(anyLong(), anyInt())).thenReturn(Set.of());
    }

    @Test
    void createChapterTestGivesTwoMinutesPerQuestionAndDistinctQuestions() {
        stubStorage(pool(15, 20, 5));

        ChapterTestResponse response = service.createChapterTest(9, request(20));

        assertEquals(40, response.durationMinutes());
        assertEquals(20, response.questionCount());
        assertEquals(20, Set.copyOf(storedRowIds()).size());
        verify(repository).insertTest(any(), eq(ExamPattern.MAIN), eq(40), eq(9L));
    }

    @Test
    void createChapterTestMixesThirtyFiftyTwentyPercent() {
        List<QuestionCandidate> candidates = pool(15, 20, 5);
        stubStorage(candidates);

        service.createChapterTest(9, request(20));

        Set<Long> stored = Set.copyOf(storedRowIds());
        assertEquals(6, countOf(candidates, stored, "easy"));
        assertEquals(10, countOf(candidates, stored, "medium"));
        assertEquals(4, countOf(candidates, stored, "hard"));
    }

    @Test
    void createChapterTestFillsFromOtherDifficultiesWhenOneRunsShort() {
        List<QuestionCandidate> candidates = pool(1, 30, 0);
        stubStorage(candidates);

        service.createChapterTest(9, request(10));

        assertEquals(10, Set.copyOf(storedRowIds()).size());
    }

    @Test
    void createChapterTestLeavesOutRecentQuestionsWhenEnoughRemain() {
        stubStorage(pool(20, 20, 0));
        Set<String> seen = IntStream.rangeClosed(1, 10).mapToObj(number -> "q" + number).collect(Collectors.toSet());
        when(recent.questionIdsInLastAttempts(9, 3)).thenReturn(seen);

        service.createChapterTest(9, request(20));

        assertTrue(storedRowIds().stream().noneMatch(rowId -> rowId <= 10));
    }

    @Test
    void createChapterTestReusesRecentQuestionsWhenTooFewRemain() {
        stubStorage(pool(10, 0, 0));
        Set<String> seen = IntStream.rangeClosed(1, 5).mapToObj(number -> "q" + number).collect(Collectors.toSet());
        when(recent.questionIdsInLastAttempts(9, 3)).thenReturn(seen);

        service.createChapterTest(9, request(10));

        assertEquals(10, Set.copyOf(storedRowIds()).size());
    }

    @Test
    void createChapterTestRejectsAPoolSmallerThanTheRequestWithTheAvailableCount() {
        stubStorage(pool(6, 0, 0));

        InsufficientQuestionsException thrown = assertThrows(InsufficientQuestionsException.class,
                () -> service.createChapterTest(9, request(10)));

        assertEquals("Only 6 questions are available for these chapters", thrown.getMessage());
    }

    private static long countOf(List<QuestionCandidate> candidates, Set<Long> stored, String difficulty) {
        return candidates.stream().filter(candidate -> stored.contains(candidate.rowId()))
                .filter(candidate -> candidate.difficulty().equals(difficulty)).count();
    }
}
