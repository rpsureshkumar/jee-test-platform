package in.jeeplatform.backend.paper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Marking for one question type, stored on a test section. The numbers follow the ticket for chapter tests
 * (+4/-1 for single correct, the pattern's usual scheme for the other types). Scoring reads the stored scheme,
 * so changing a number here never touches tests that already exist.
 */
final class SectionMarking {

    private SectionMarking() {
    }

    static String sectionName(String type) {
        return switch (type) {
            case "single" -> "Single correct";
            case "multiple" -> "One or more correct";
            default -> "Numerical value";
        };
    }

    /** Order in which sections appear in the test. */
    static int typeOrder(String type) {
        return switch (type) {
            case "single" -> 1;
            case "multiple" -> 2;
            default -> 3;
        };
    }

    static Map<String, Object> schemeFor(String type, ExamPattern pattern) {
        return switch (type) {
            case "single" -> scheme(4, -1, null);
            case "multiple" -> scheme(4, -2, List.of(
                    Map.of("when", "only correct options chosen, 3 of 4 correct options", "marks", 3),
                    Map.of("when", "only correct options chosen, 2 of 3 or more correct options", "marks", 2),
                    Map.of("when", "only correct options chosen, 1 of 2 or more correct options", "marks", 1)));
            default -> pattern == ExamPattern.MAIN ? scheme(4, -1, null) : scheme(4, 0, null);
        };
    }

    private static Map<String, Object> scheme(int correct, int wrong, List<Map<String, Object>> partial) {
        Map<String, Object> scheme = new LinkedHashMap<>();
        scheme.put("correct", correct);
        scheme.put("wrong", wrong);
        scheme.put("unattempted", 0);
        if (partial != null) {
            scheme.put("partial", partial);
        }
        return scheme;
    }
}
