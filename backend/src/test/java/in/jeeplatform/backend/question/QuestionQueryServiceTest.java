package in.jeeplatform.backend.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class QuestionQueryServiceTest {

    private final QuestionQueryRepository repository = mock(QuestionQueryRepository.class);
    private final QuestionQueryService service = new QuestionQueryService(repository);
    private final QuestionFilter physics = new QuestionFilter("Physics", "optics", null, null, null, null);

    @Test
    void pageTwoSkipsTheFirstTwentyAndCountsIgnoreTheChapter() {
        when(repository.count(physics)).thenReturn(60L);
        when(repository.findPage(physics, 20, 20)).thenReturn(List.of());
        when(repository.countByChapter(any())).thenReturn(List.of(new ChapterCountResponse("Physics", "optics", 5)));

        QuestionPageResponse response = service.findPage(physics, 2);

        assertThat(response.total()).isEqualTo(60);
        assertThat(response.page()).isEqualTo(2);
        assertThat(response.chapterCounts()).hasSize(1);
        verify(repository).countByChapter(eq(new QuestionFilter("Physics", null, null, null, null, null)));
    }

    @Test
    void anUnknownQuestionIsReportedAsNotFound() {
        when(repository.findDetail(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findDetail(7L))
                .isInstanceOf(QuestionNotFoundException.class)
                .hasMessage("Question not found");
    }
}
