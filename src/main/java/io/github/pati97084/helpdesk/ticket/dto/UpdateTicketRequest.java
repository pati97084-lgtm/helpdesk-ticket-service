package io.github.pati97084.helpdesk.ticket.dto;

import io.github.pati97084.helpdesk.ticket.TicketPriority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Partial update; null fields are left unchanged. {@code tags} replaces the whole set.
 *
 * @param actorAgentId the agent making the change, recorded in the audit trail
 */
public record UpdateTicketRequest(
        @NotNull Long actorAgentId,
        @Size(min = 1, max = 200) String subject,
        TicketPriority priority,
        Long teamId,
        List<String> tags) {
}
