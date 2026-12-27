package in.jeeplatform.backend.paper;

/** A marking-scheme file that cannot be turned into a paper; the message is shown to the admin. */
class InvalidPaperFileException extends RuntimeException {

    InvalidPaperFileException(String message) {
        super(message);
    }
}
