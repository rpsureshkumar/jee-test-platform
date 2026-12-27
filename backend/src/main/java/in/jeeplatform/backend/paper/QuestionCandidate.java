package in.jeeplatform.backend.paper;

/** An approved question that a test may use; rowId is the questions.id of the current version. */
record QuestionCandidate(long rowId, String questionId, String difficulty, String type) {
}
