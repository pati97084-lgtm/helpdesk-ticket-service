package io.github.pati97084.helpdesk.ticket.dto;

import io.github.pati97084.helpdesk.ticket.TicketChannel;
import io.github.pati97084.helpdesk.ticket.TicketPriority;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Either {@code customerId} or {@code customer} identifies who raised the ticket.
 *
 * @param priority optional, defaults to {@code NORMAL}
 * @param teamId optional; with auto-assignment on, the least busy agent of the team gets the ticket
 */
public record CreateTicketRequest(
        @NotBlank @Size(max = 200) String subject,
        @NotBlank @Size(max = 10_000) String description,
        TicketPriority priority,
        @NotNull TicketChannel channel,
        Long customerId,
        @Valid NewCustomer customer,
        Long teamId,
        List<String> tags) {
}
