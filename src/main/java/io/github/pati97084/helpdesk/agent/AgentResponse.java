package io.github.pati97084.helpdesk.agent;

import java.time.Instant;

public record AgentResponse(
        Long id,
        String email,
        String displayName,
        AgentRole role,
        Long teamId,
        String teamName,
        boolean active,
        int maxOpenTickets,
        Instant lastAssignedAt) {

    public static AgentResponse from(Agent agent) {
        return new AgentResponse(
                agent.getId(),
                agent.getEmail(),
                agent.getDisplayName(),
                agent.getRole(),
                agent.getTeam() == null ? null : agent.getTeam().getId(),
                agent.getTeam() == null ? null : agent.getTeam().getName(),
                agent.isActive(),
                agent.getMaxOpenTickets(),
                agent.getLastAssignedAt());
    }
}
