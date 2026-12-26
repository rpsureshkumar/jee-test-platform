package in.jeeplatform.backend.question;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only; the role check is done for the whole /api/admin prefix by AdminAccessFilter. */
@RestController
@RequestMapping("/api/admin/questions")
public class QuestionImportController {

    private final QuestionImportService questionImportService;

    QuestionImportController(QuestionImportService questionImportService) {
        this.questionImportService = questionImportService;
    }

    @PostMapping("/import")
    public QuestionImportSummary importQuestions() {
        return questionImportService.importAll();
    }
}
