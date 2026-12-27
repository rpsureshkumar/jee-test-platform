package in.jeeplatform.backend.attempt;

/** The test or attempt does not exist, or belongs to another student; the client cannot tell which. */
public class AttemptNotFoundException extends RuntimeException {

    public AttemptNotFoundException(String message) {
        super(message);
    }
}
