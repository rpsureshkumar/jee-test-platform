package in.jeeplatform.backend.testclock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Active only with the "test-clock" profile, which production never sets. */
@Configuration
@Profile("test-clock")
class TestClockConfiguration {

    @Bean
    MovableClock clock() {
        return new MovableClock();
    }

    @Bean
    TestClockController testClockController(MovableClock clock) {
        return new TestClockController(clock);
    }
}
