package in.jeeplatform.backend.paper;

import java.util.Map;

/** One section of a test; maxMarks is what a student scores with every question fully correct. */
public record TestSectionResponse(String name, String subject, int position, int questionCount, double maxMarks,
        Map<String, Object> markingScheme) {
}
