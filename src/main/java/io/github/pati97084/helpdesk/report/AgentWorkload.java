package io.github.pati97084.helpdesk.report;

public record AgentWorkload(
        Long agentId,
        String name,
        String team,
        boolean active,
        long activeTickets,
        int maxOpenTickets,
        long resolvedInPeriod) {
}
