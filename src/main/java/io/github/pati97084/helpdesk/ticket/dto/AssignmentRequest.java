package io.github.pati97084.helpdesk.ticket.dto;

/**
 * Assign a ticket to {@code agentId}, or set {@code auto} to let the service pick the
 * least busy agent in the ticket's team.
 *
 * @param actorAgentId who is making the change; null for integrations acting as the system
 */
public record AssignmentRequest(Long agentId, Boolean auto, Long actorAgentId) {
}
