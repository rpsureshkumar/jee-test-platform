package in.jeeplatform.backend.progress;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** The admin path is role-checked by AdminAccessFilter; the student path always reads the signed-in user. */
@RestController
public class ProgressController {

    private final ProgressService progressService;

    ProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    @GetMapping("/api/students/me/progress")
    public ProgressResponse findOwnProgress(HttpServletRequest request) {
        long studentId = SessionUserAccess.find(request).orElseThrow(NotSignedInException::new).id();
        return progressService.findProgress(studentId);
    }

    @GetMapping("/api/admin/students/{id}/progress")
    public ProgressResponse findStudentProgress(@PathVariable long id) {
        return progressService.findProgress(id);
    }
}
