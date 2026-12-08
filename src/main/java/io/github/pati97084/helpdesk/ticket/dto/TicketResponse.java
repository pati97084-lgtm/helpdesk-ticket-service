package io.github.pati97084.helpdesk.ticket.dto;

import io.github.pati97084.helpdesk.ticket.TicketChannel;
import io.github.pati97084.helpdesk.ticket.TicketPriority;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import java.time.Instant;
import java.util.List;

public record TicketResponse(
        Long id,
        String reference,
        String subject,
        String description,
        TicketStatus status,
        TicketPriority priority,
        TicketChannel channel,
        Long customerId,
        String customerName,
        String customerEmail,
        Long teamId,
        String teamName,
        Long assigneeId,
        String assigneeName,
        List<String> tags,
        Instant createdAt,
        Instant updatedAt,
        Instant resolvedAt,
        Instant closedAt,
        SlaResponse sla) {
}
