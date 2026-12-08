package io.github.pati97084.helpdesk.support;

import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Replaces the system clock in integration tests. Tests start on Monday 1 March 2027 at
 * 10:00 London time (GMT, so also 10:00 UTC), inside business hours.
 */
@TestConfiguration
public class TestClockConfig {

    public static final Instant MONDAY_10AM = Instant.parse("2027-03-01T10:00:00Z");

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock(MONDAY_10AM);
    }
}
