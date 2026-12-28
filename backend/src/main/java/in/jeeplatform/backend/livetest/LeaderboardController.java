package in.jeeplatform.backend.livetest;

import jakarta.servlet.http.HttpServletRequest;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping("/api/live-tests/{id}/leaderboard")
    public LiveTestLeaderboardResponse leaderboard(@PathVariable long id, HttpServletRequest http) {
        long viewerId = SessionUserAccess.find(http).orElseThrow(NotSignedInException::new).id();
        return leaderboardService.read(id, viewerId);
    }
}
