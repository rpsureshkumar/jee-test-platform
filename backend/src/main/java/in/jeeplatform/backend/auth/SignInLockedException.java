package in.jeeplatform.backend.auth;

public class SignInLockedException extends RuntimeException {

    public SignInLockedException() {
        super("Too many failed attempts. Try again in 15 minutes");
    }
}
