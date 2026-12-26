package in.jeeplatform.backend.student;

public class StudentConfirmationException extends RuntimeException {

    public StudentConfirmationException() {
        super("Type the student's email to confirm");
    }
}
