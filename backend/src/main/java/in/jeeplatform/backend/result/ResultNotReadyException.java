package in.jeeplatform.backend.result;

/** The attempt exists and is the student's, but its result cannot be shown yet. */
public class ResultNotReadyException extends RuntimeException {

    public ResultNotReadyException(String message) {
        super(message);
    }
}
