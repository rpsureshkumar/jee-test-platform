package in.jeeplatform.backend.paper;

import java.util.List;
import java.util.Map;

/**
 * One past paper as its marking-scheme file describes it. Every subject has the same sections, so
 * {@code sections} is the layout of one subject.
 */
record PaperDefinition(String id, String exam, int year, int paper, List<String> subjects, List<SectionRule> sections) {

    String title() {
        return exam + " " + year + " Paper " + paper;
    }

    /** The label admins read in the import summary, for example "2024 Paper 1". */
    String shortLabel() {
        return year + " Paper " + paper;
    }

    String examPattern() {
        return "JEE Main".equals(exam) ? "MAIN" : "ADVANCED";
    }

    int questionsPerSubject() {
        return sections.stream().mapToInt(SectionRule::questions).sum();
    }

    /** {@code scheme} is stored as the section's marking scheme; {@code questions} is how many it holds. */
    record SectionRule(int number, int questions, Map<String, Object> scheme) {
    }
}
