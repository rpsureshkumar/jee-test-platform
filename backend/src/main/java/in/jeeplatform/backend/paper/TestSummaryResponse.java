package in.jeeplatform.backend.paper;

import java.util.List;

public record TestSummaryResponse(long id, TestKind kind, String examPattern, String title, int durationMinutes,
        int questionCount, double totalMarks, List<TestSectionResponse> sections) {
}
