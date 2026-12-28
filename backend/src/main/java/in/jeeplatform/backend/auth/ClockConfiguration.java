package in.jeeplatform.backend.auth;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** The real clock; the "test-clock" profile replaces it with a movable one for the end-to-end journeys. */
@Configuration
@Profile("!test-clock")
class ClockConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
