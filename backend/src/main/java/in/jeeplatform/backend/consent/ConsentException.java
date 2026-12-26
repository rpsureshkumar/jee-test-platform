package in.jeeplatform.backend.consent;

import org.springframework.http.HttpStatus;

/** A consent request that cannot be honoured; carries the status and error code the client should see. */
public class ConsentException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ConsentException(HttpStatus status, String code, String message) {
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
