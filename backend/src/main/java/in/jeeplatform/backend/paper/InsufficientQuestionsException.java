package in.jeeplatform.backend.paper;

public class InsufficientQuestionsException extends RuntimeException {

    public InsufficientQuestionsException(int available) {
        super("Only " + available + " questions are available for these chapters");
    }
}
