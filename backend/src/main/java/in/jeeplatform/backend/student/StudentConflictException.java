package in.jeeplatform.backend.student;

/** The request is valid but clashes with existing data, such as the student limit or a used email. */
public class StudentConflictException extends RuntimeException {

    public StudentConflictException(String message) {
        super(message);
    }
}
