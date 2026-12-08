package io.github.pati97084.helpdesk.sla;

import java.time.Duration;

/**
 * Business-time targets for one priority.
 *
 * @param firstResponse time allowed until an agent first replies publicly
 * @param resolution time allowed until the ticket is resolved, excluding paused periods
 */
public record SlaTarget(Duration firstResponse, Duration resolution) {

    public SlaTarget {
        if (firstResponse == null || resolution == null) {
            throw new IllegalArgumentException("Both firstResponse and resolution are required");
        }
        if (firstResponse.isNegative() || firstResponse.isZero() || resolution.isNegative() || resolution.isZero()) {
            throw new IllegalArgumentException("SLA targets must be positive");
        }
        if (firstResponse.compareTo(resolution) > 0) {
            throw new IllegalArgumentException("firstResponse cannot be longer than resolution");
        }
    }
}
