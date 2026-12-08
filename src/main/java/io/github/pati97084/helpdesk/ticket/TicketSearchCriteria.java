package io.github.pati97084.helpdesk.ticket;

import java.util.List;

/**
 * Query-string filters for ticket search; all optional and combined with AND.
 * Repeat {@code status} or {@code priority} to match any of several values.
 *
 * @param breached true for tickets that missed either SLA target, false for those that did not
 */
public record TicketSearchCriteria(
        List<TicketStatus> status,
        List<TicketPriority> priority,
        Long assigneeId,
        Boolean unassigned,
        Long teamId,
        Long customerId,
        String tag,
        String q,
        Boolean breached) {

    public static TicketSearchCriteria none() {
        return new TicketSearchCriteria(null, null, null, null, null, null, null, null, null);
    }
}
