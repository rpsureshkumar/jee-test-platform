package in.jeeplatform.backend.paper;

import java.util.List;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Any signed-in user may list tests; an unknown kind is a 400 through the shared parameter handling. */
@RestController
@RequestMapping("/api/tests")
public class TestListController {

    private final TestListService testListService;

    TestListController(TestListService testListService) {
        this.testListService = testListService;
    }

    @GetMapping
    public List<TestSummaryResponse> list(@RequestParam(required = false) TestKind kind,
            HttpServletRequest request) {
        SessionUserAccess.find(request).orElseThrow(NotSignedInException::new);
        return testListService.findTests(kind);
    }
}
