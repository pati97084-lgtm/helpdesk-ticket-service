package io.github.pati97084.helpdesk.config;

import io.github.pati97084.helpdesk.sla.SlaTarget;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param ticketPrefix prefix of human-readable ticket references, e.g. {@code HD-1042}
 * @param autoAssign whether new tickets with a team are assigned to the least busy agent
 * @param autoCloseResolvedAfter resolved tickets without a customer reply are closed after this long
 * @param businessHours the support team's working calendar; SLA targets are counted in it
 * @param sla targets keyed by lower-case priority name ({@code urgent}, {@code high}, ...)
 */
@ConfigurationProperties(prefix = "helpdesk")
public record HelpdeskProperties(
        @DefaultValue("HD") String ticketPrefix,
        @DefaultValue("true") boolean autoAssign,
        @DefaultValue("P3D") Duration autoCloseResolvedAfter,
        @DefaultValue BusinessHours businessHours,
        Map<String, SlaTarget> sla) {

    /**
     * @param opensAt local opening time, {@code HH:mm}
     * @param closesAt local closing time, {@code HH:mm}
     * @param holidays ISO dates ({@code yyyy-MM-dd}) on which the desk is closed
     */
    public record BusinessHours(
            @DefaultValue("UTC") ZoneId zone,
            @DefaultValue("09:00") String opensAt,
            @DefaultValue("17:00") String closesAt,
            @DefaultValue({"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"}) Set<DayOfWeek> workingDays,
            List<String> holidays) {
    }
}
