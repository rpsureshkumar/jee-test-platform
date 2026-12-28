package in.jeeplatform.backend.attempt;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AttemptController {

    private final AttemptService attemptService;

    AttemptController(AttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @PostMapping("/api/tests/{testId}/attempts")
    public ResponseEntity<AttemptResponse> start(@PathVariable long testId, HttpServletRequest http) {
        AttemptService.StartResult result = attemptService.startOrResume(studentId(http), testId);
        return result.created() ? ResponseEntity.status(201).body(result.attempt())
                : ResponseEntity.ok(result.attempt());
    }

    @PostMapping("/api/live-tests/{liveTestId}/attempts")
    public ResponseEntity<AttemptResponse> startLive(@PathVariable long liveTestId, HttpServletRequest http) {
        AttemptService.StartResult result = attemptService.startLive(studentId(http), liveTestId);
        return result.created() ? ResponseEntity.status(201).body(result.attempt())
                : ResponseEntity.ok(result.attempt());
    }

    @GetMapping("/api/attempts/{attemptId}")
    public AttemptResponse get(@PathVariable long attemptId, HttpServletRequest http) {
        return attemptService.getAttempt(studentId(http), attemptId);
    }

    @PutMapping("/api/attempts/{attemptId}/answers/{questionId}")
    public SavedResponse saveAnswer(@PathVariable long attemptId, @PathVariable long questionId,
            @Valid @RequestBody AnswerRequest request, HttpServletRequest http) {
        return attemptService.saveAnswer(studentId(http), attemptId, questionId, request);
    }

    @PostMapping("/api/attempts/{attemptId}/submit")
    public SubmitResponse submit(@PathVariable long attemptId, HttpServletRequest http) {
        return attemptService.submit(studentId(http), attemptId);
    }

    private static long studentId(HttpServletRequest http) {
        return SessionUserAccess.find(http).orElseThrow(NotSignedInException::new).id();
    }
}
