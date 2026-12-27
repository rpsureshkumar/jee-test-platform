package in.jeeplatform.backend.attempt;

/** A live test cannot be started now: it has not opened yet or its window has closed. */
public class LiveTestWindowException extends RuntimeException {

    public LiveTestWindowException(String message) {
        super(message);
    }
}
