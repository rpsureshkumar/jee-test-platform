package in.jeeplatform.backend.question;

public record QuestionSummaryResponse(long id, String questionId, String exam, Integer year, String subject,
        String chapter, String topic, String difficulty, String type, String status, String stem) {
}
