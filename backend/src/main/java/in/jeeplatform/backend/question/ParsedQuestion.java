package in.jeeplatform.backend.question;

import java.util.List;
import java.util.Map;

/** A validated question file, ready to be stored. Options are null for numerical questions. */
record ParsedQuestion(String questionId, String exam, Integer year, Integer paper, Integer number, String subject,
        String chapter, String topic, String difficulty, String type, String stem, List<Map<String, Object>> options,
        Map<String, Object> answer, String solution, String status, List<MediaReference> media) {

    record MediaReference(String file, String altText) {
    }
}
