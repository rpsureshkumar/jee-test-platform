package in.jeeplatform.backend.result;

import jakarta.servlet.http.HttpServletRequest;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ResultController {

    private final ResultService resultService;

    ResultController(ResultService resultService) {
        this.resultService = resultService;
    }

    @GetMapping("/api/attempts/{attemptId}/result")
    public ResultResponse get(@PathVariable long attemptId, HttpServletRequest http) {
        long studentId = SessionUserAccess.find(http).orElseThrow(NotSignedInException::new).id();
        return resultService.getResult(studentId, attemptId);
    }
}
