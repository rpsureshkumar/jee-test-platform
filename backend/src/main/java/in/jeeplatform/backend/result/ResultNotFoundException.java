package in.jeeplatform.backend.result;

/** No such attempt, or it belongs to another student; the client cannot tell which. */
public class ResultNotFoundException extends RuntimeException {

    public ResultNotFoundException(String message) {
        super(message);
    }
}
