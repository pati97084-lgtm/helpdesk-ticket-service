package io.github.pati97084.helpdesk.macro;

import io.github.pati97084.helpdesk.ticket.TicketStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * @param body reply text; may use {@code {{customer.name}}}, {@code {{customer.firstName}}},
 *     {@code {{ticket.reference}}}, {@code {{ticket.subject}}} and {@code {{agent.name}}}
 * @param setStatus optional status to move the ticket to after replying
 * @param addTags optional tags to add to the ticket
 */
public record CreateMacroRequest(
        @NotBlank @Size(max = 80) String name,
        @NotBlank @Size(max = 5000) String body,
        TicketStatus setStatus,
        @Size(max = 10) List<String> addTags) {
}
