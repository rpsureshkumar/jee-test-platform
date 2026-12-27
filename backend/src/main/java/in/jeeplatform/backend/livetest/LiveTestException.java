package in.jeeplatform.backend.livetest;

import org.springframework.http.HttpStatus;

/** A live test request that cannot be honoured; carries the status and error code the client should see. */
public class LiveTestException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    LiveTestException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
