package in.jeeplatform.backend.livetest;

import java.time.OffsetDateTime;
import java.util.List;

/** serverNow lets the browser show a countdown that does not depend on the computer's own clock. */
public record UpcomingLiveTestsResponse(OffsetDateTime serverNow, List<Entry> liveTests) {

    public record Entry(long id, String title, int durationMinutes, OffsetDateTime startTime,
            OffsetDateTime endTime, String status, boolean joined, Long attemptId) {
    }
}
