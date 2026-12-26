package in.jeeplatform.backend.error;

/** The one error body every endpoint returns. */
public record ErrorResponse(String code, String message) {
}
