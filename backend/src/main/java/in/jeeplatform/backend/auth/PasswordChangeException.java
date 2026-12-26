package in.jeeplatform.backend.auth;

/** The new password cannot be set; the code tells the screen which field to mark. */
public class PasswordChangeException extends RuntimeException {

    private final String code;

    public PasswordChangeException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
