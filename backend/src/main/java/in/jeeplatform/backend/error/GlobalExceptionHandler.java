package in.jeeplatform.backend.error;

import java.util.stream.Collectors;

import in.jeeplatform.backend.attempt.AttemptClosedException;
import in.jeeplatform.backend.attempt.AttemptNotFoundException;
import in.jeeplatform.backend.attempt.InvalidAnswerException;
import in.jeeplatform.backend.attempt.LiveTestWindowException;
import in.jeeplatform.backend.auth.InvalidCredentialsException;
import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.PasswordChangeException;
import in.jeeplatform.backend.auth.SignInLockedException;
import in.jeeplatform.backend.consent.ConsentException;
import in.jeeplatform.backend.livetest.LiveTestException;
import in.jeeplatform.backend.result.ResultNotFoundException;
import in.jeeplatform.backend.result.ResultNotReadyException;
import in.jeeplatform.backend.paper.InsufficientQuestionsException;
import in.jeeplatform.backend.question.QuestionNotFoundException;
import in.jeeplatform.backend.student.StudentConfirmationException;
import in.jeeplatform.backend.student.StudentConflictException;
import in.jeeplatform.backend.student.StudentNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound() {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed() {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Method not allowed");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> startsWithCapital(fieldError.getDefaultMessage())
                        ? fieldError.getDefaultMessage()
                        : fieldError.getField() + " " + fieldError.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    @ExceptionHandler(ConsentException.class)
    public ResponseEntity<ErrorResponse> handleConsent(ConsentException exception) {
        return ResponseEntity.status(exception.status())
                .body(new ErrorResponse(exception.code(), exception.getMessage()));
    }

    @ExceptionHandler(LiveTestException.class)
    public ResponseEntity<ErrorResponse> handleLiveTest(LiveTestException exception) {
        return ResponseEntity.status(exception.status())
                .body(new ErrorResponse(exception.code(), exception.getMessage()));
    }

    @ExceptionHandler(StudentConflictException.class)
    public ResponseEntity<ErrorResponse> handleStudentConflict(StudentConflictException exception) {
        return build(HttpStatus.CONFLICT, "CONFLICT", exception.getMessage());
    }

    @ExceptionHandler(StudentConfirmationException.class)
    public ResponseEntity<ErrorResponse> handleStudentConfirmation(StudentConfirmationException exception) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", exception.getMessage());
    }

    @ExceptionHandler(StudentNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleStudentNotFound(StudentNotFoundException exception) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(QuestionNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleQuestionNotFound(QuestionNotFoundException exception) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(AttemptNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleAttemptNotFound(AttemptNotFoundException exception) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(ResultNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResultNotFound(ResultNotFoundException exception) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler(ResultNotReadyException.class)
    public ResponseEntity<ErrorResponse> handleResultNotReady(ResultNotReadyException exception) {
        return build(HttpStatus.CONFLICT, "RESULT_NOT_READY", exception.getMessage());
    }

    @ExceptionHandler(AttemptClosedException.class)
    public ResponseEntity<ErrorResponse> handleAttemptClosed(AttemptClosedException exception) {
        return build(HttpStatus.CONFLICT, "ATTEMPT_CLOSED", exception.getMessage());
    }

    @ExceptionHandler(LiveTestWindowException.class)
    public ResponseEntity<ErrorResponse> handleLiveTestWindow(LiveTestWindowException exception) {
        return build(HttpStatus.CONFLICT, "LIVE_TEST_WINDOW", exception.getMessage());
    }

    @ExceptionHandler(InvalidAnswerException.class)
    public ResponseEntity<ErrorResponse> handleInvalidAnswer(InvalidAnswerException exception) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", exception.getMessage());
    }

    @ExceptionHandler(InsufficientQuestionsException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientQuestions(InsufficientQuestionsException exception) {
        return build(HttpStatus.UNPROCESSABLE_CONTENT, "NOT_ENOUGH_QUESTIONS", exception.getMessage());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleParameterValidation(HandlerMethodValidationException exception) {
        String message = exception.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream())
                .map(error -> error.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCredentials(InvalidCredentialsException exception) {
        return build(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", exception.getMessage());
    }

    @ExceptionHandler(PasswordChangeException.class)
    public ResponseEntity<ErrorResponse> handlePasswordChange(PasswordChangeException exception) {
        return build(HttpStatus.BAD_REQUEST, exception.code(), exception.getMessage());
    }

    @ExceptionHandler(NotSignedInException.class)
    public ResponseEntity<ErrorResponse> handleNotSignedIn(NotSignedInException exception) {
        return build(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", exception.getMessage());
    }

    @ExceptionHandler(SignInLockedException.class)
    public ResponseEntity<ErrorResponse> handleSignInLocked(SignInLockedException exception) {
        return build(HttpStatus.TOO_MANY_REQUESTS, "SIGN_IN_LOCKED", exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleBadParameter(MethodArgumentTypeMismatchException exception) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", exception.getName() + " is not valid");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody() {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Request body is missing or malformed");
    }

    // The cause goes to the log only; clients never see exception details.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        LOGGER.error("Unhandled exception", exception);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong");
    }

    // A message that starts with a capital is already a full sentence for the user ("Parent email is required");
    // the older lower-case messages ("is required") still need the field name in front.
    private static boolean startsWithCapital(String message) {
        return message != null && !message.isEmpty() && Character.isUpperCase(message.charAt(0));
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
    }
}
