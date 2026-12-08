package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.config.HelpdeskProperties;
import io.github.pati97084.helpdesk.sla.BusinessCalendar;
import io.github.pati97084.helpdesk.ticket.dto.SlaResponse;
import io.github.pati97084.helpdesk.ticket.dto.TicketResponse;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** Builds API responses; must be called inside a transaction because it walks lazy associations. */
@Component
public class TicketMapper {

    private final String prefix;
    private final BusinessCalendar calendar;
    private final Clock clock;

    public TicketMapper(HelpdeskProperties properties, BusinessCalendar calendar, Clock clock) {
        this.prefix = properties.ticketPrefix();
        this.calendar = calendar;
        this.clock = clock;
    }

    public String reference(Ticket ticket) {
        return TicketReference.format(prefix, ticket.getId());
    }

    public TicketResponse toResponse(Ticket ticket) {
        Instant now = clock.instant();
        return new TicketResponse(
                ticket.getId(),
                reference(ticket),
                ticket.getSubject(),
                ticket.getDescription(),
                ticket.getStatus(),
                ticket.getPriority(),
                ticket.getChannel(),
                ticket.getCustomer().getId(),
                ticket.getCustomer().getName(),
                ticket.getCustomer().getEmail(),
                ticket.getTeam() == null ? null : ticket.getTeam().getId(),
                ticket.getTeam() == null ? null : ticket.getTeam().getName(),
                ticket.getAssignee() == null ? null : ticket.getAssignee().getId(),
                ticket.getAssignee() == null ? null : ticket.getAssignee().getDisplayName(),
                ticket.getTags().stream().sorted().toList(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt(),
                ticket.getResolvedAt(),
                ticket.getClosedAt(),
                new SlaResponse(
                        ticket.getFirstResponseDueAt(),
                        ticket.getFirstRespondedAt(),
                        ticket.isFirstResponseBreached(),
                        ticket.getResolutionDueAt(),
                        ticket.isResolutionBreached(),
                        ticket.getStatus().isSlaPaused(),
                        Math.max(0, ticket.resolutionTimeUsed(calendar, now).toMinutes())));
    }
}
