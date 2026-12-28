package in.jeeplatform.backend.testclock;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class MovableClockTest {

    @Test
    void movesToTheGivenInstantAndKeepsRunning() {
        MovableClock clock = new MovableClock();
        Instant target = Instant.now().plus(Duration.ofDays(2));

        clock.moveTo(target);

        assertThat(clock.instant()).isBetween(target, target.plusSeconds(5));
    }

    @Test
    void canMoveBackwards() {
        MovableClock clock = new MovableClock();
        Instant target = Instant.now().minus(Duration.ofHours(3));

        clock.moveTo(target);

        assertThat(clock.instant()).isBetween(target, target.plusSeconds(5));
    }
}
