package in.jeeplatform.backend.paper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tests")
public class ChapterTestController {

    private final ChapterTestService chapterTestService;

    ChapterTestController(ChapterTestService chapterTestService) {
        this.chapterTestService = chapterTestService;
    }

    @PostMapping("/chapter")
    @ResponseStatus(HttpStatus.CREATED)
    public ChapterTestResponse create(@Valid @RequestBody ChapterTestRequest request, HttpServletRequest http) {
        long studentId = SessionUserAccess.find(http).orElseThrow(NotSignedInException::new).id();
        return chapterTestService.createChapterTest(studentId, request);
    }
}
