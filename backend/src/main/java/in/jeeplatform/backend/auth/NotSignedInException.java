package in.jeeplatform.backend.auth;

public class NotSignedInException extends RuntimeException {

    public NotSignedInException() {
        super("Sign in required");
    }
}
