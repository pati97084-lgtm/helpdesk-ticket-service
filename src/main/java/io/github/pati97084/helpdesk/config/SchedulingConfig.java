package io.github.pati97084.helpdesk.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Scheduling can be switched off, e.g. in tests or on all but one instance. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "helpdesk.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
