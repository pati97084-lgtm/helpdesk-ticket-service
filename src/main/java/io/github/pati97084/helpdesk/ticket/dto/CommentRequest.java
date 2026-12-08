package io.github.pati97084.helpdesk.ticket.dto;

import io.github.pati97084.helpdesk.ticket.AuthorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param agentId required for agent comments
 * @param customerId optional for customer comments; must be the ticket's customer
 * @param internal agent-only note, never shown to the customer
 */
public record CommentRequest(
        @NotNull AuthorType authorType,
        Long agentId,
        Long customerId,
        @NotBlank @Size(max = 10_000) String body,
        boolean internal) {
}
