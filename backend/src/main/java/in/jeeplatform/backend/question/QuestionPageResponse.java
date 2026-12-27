package in.jeeplatform.backend.question;

import java.util.List;

/** chapterCounts follow the other filters but ignore the chapter filter, so the admin can still see the siblings. */
public record QuestionPageResponse(List<QuestionSummaryResponse> questions, int page, int pageSize, long total,
        List<ChapterCountResponse> chapterCounts) {
}
