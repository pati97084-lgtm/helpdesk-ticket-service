package io.github.pati97084.helpdesk.sla;

import io.github.pati97084.helpdesk.config.HelpdeskProperties;
import io.github.pati97084.helpdesk.ticket.TicketPriority;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * SLA targets per priority. Priorities missing from configuration fall back to the
 * built-in defaults below.
 */
@Component
public class SlaPolicy {

    static final Map<TicketPriority, SlaTarget> DEFAULTS = Map.of(
            TicketPriority.URGENT, new SlaTarget(Duration.ofHours(1), Duration.ofHours(4)),
            TicketPriority.HIGH, new SlaTarget(Duration.ofHours(2), Duration.ofHours(8)),
            TicketPriority.NORMAL, new SlaTarget(Duration.ofHours(4), Duration.ofHours(24)),
            TicketPriority.LOW, new SlaTarget(Duration.ofHours(8), Duration.ofHours(40)));

    private final Map<TicketPriority, SlaTarget> targets = new EnumMap<>(TicketPriority.class);

    @Autowired
    public SlaPolicy(HelpdeskProperties properties) {
        this(properties.sla());
    }

    SlaPolicy(Map<String, SlaTarget> configured) {
        for (TicketPriority priority : TicketPriority.values()) {
            SlaTarget target = configured == null ? null : configured.get(priority.name().toLowerCase(Locale.ROOT));
            targets.put(priority, target != null ? target : DEFAULTS.get(priority));
        }
    }

    public static SlaPolicy defaults() {
        return new SlaPolicy(Map.of());
    }

    public SlaTarget targetFor(TicketPriority priority) {
        return targets.get(priority);
    }
}
