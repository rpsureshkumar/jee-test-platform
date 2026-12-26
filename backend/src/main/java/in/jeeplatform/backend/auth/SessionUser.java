package in.jeeplatform.backend.auth;

/** The signed-in person as stored in the session and returned by the API. */
public record SessionUser(long id, String role, String displayName, String email, boolean mustChangePassword) {
}
