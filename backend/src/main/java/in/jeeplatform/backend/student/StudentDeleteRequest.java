package in.jeeplatform.backend.student;

/** The admin types the student's email to confirm; a missing or wrong value is refused by the service. */
public record StudentDeleteRequest(String email) {
}
