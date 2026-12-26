package in.jeeplatform.backend.question;

import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only; the role check is done for the whole /api/admin prefix by AdminAccessFilter. No class-level
 * {@code @Validated}: that swaps Spring MVC's parameter validation for a proxy whose exception becomes a 500.
 */
@RestController
@RequestMapping("/api/admin/questions")
public class QuestionListController {

    private final QuestionQueryService questionQueryService;

    QuestionListController(QuestionQueryService questionQueryService) {
        this.questionQueryService = questionQueryService;
    }

    @GetMapping
    public QuestionPageResponse list(@RequestParam(required = false) String subject,
            @RequestParam(required = false) String chapter, @RequestParam(required = false) String type,
            @RequestParam(required = false) String difficulty, @RequestParam(required = false) String exam,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "Page must be 1 or more") int page) {
        return questionQueryService.findPage(new QuestionFilter(subject, chapter, type, difficulty, exam, year), page);
    }

    @GetMapping("/{id}")
    public QuestionDetailResponse detail(@PathVariable long id) {
        return questionQueryService.findDetail(id);
    }
}
