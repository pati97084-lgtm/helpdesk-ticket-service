package io.github.pati97084.helpdesk.ticket.dto;

import io.github.pati97084.helpdesk.ticket.TicketStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param note optional internal note stored with the change
 */
public record StatusChangeRequest(
        @NotNull TicketStatus status,
        @NotNull Long agentId,
        @Size(max = 10_000) String note) {
}
