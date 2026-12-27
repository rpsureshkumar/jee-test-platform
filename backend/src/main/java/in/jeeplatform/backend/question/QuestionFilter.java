package in.jeeplatform.backend.question;

/** Optional narrowing for the admin question list; a null field means "any". */
public record QuestionFilter(String subject, String chapter, String type, String difficulty, String exam,
        Integer year) {

    QuestionFilter withoutChapter() {
        return new QuestionFilter(subject, null, type, difficulty, exam, year);
    }
}
