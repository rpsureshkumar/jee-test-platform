package in.jeeplatform.backend.livetest;

import jakarta.servlet.http.HttpServletRequest;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUser;
import in.jeeplatform.backend.auth.SessionUserAccess;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UpcomingLiveTestController {

    private final LiveTestService liveTestService;

    UpcomingLiveTestController(LiveTestService liveTestService) {
        this.liveTestService = liveTestService;
    }

    @GetMapping("/api/live-tests/upcoming")
    public UpcomingLiveTestsResponse upcoming(HttpServletRequest http) {
        SessionUser user = SessionUserAccess.find(http).orElseThrow(NotSignedInException::new);
        return liveTestService.findUpcoming(user.id());
    }
}
