package in.jeeplatform.backend.student;

/** Returned once, when a student is added; the temporary password is not stored in readable form. */
public record StudentWithPasswordResponse(StudentResponse student, String temporaryPassword) {
}
