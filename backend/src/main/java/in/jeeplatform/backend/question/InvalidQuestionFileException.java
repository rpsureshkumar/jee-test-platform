package in.jeeplatform.backend.question;

/** A question file that cannot be imported; the message is the reason reported to the admin. */
class InvalidQuestionFileException extends RuntimeException {

    InvalidQuestionFileException(String message) {
        super(message);
    }
}
