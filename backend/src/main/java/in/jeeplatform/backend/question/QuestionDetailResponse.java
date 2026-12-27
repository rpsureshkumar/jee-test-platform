package in.jeeplatform.backend.question;

import java.util.List;

import tools.jackson.databind.JsonNode;

public record QuestionDetailResponse(long id, String questionId, String exam, Integer year, Integer paper,
        Integer number, String subject, String chapter, String topic, String difficulty, String type, String status,
        String stem, JsonNode options, JsonNode answer, String solution, List<QuestionMediaResponse> media) {
}
