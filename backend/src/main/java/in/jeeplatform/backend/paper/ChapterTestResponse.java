package in.jeeplatform.backend.paper;

import java.util.List;
import java.util.Map;

public record ChapterTestResponse(long id, String title, String kind, ExamPattern pattern, int durationMinutes,
        int questionCount, List<Section> sections) {

    /** questionRowIds are questions.id values, in the order the student sees them. */
    public record Section(String name, Map<String, Object> markingScheme, List<Long> questionRowIds) {
    }
}
