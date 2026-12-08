package io.github.pati97084.helpdesk.agent;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** Partial update; null fields are left as they are. */
public record UpdateAgentRequest(
        @Size(min = 1, max = 100) String displayName,
        AgentRole role,
        Long teamId,
        Boolean removeFromTeam,
        @Min(1) @Max(500) Integer maxOpenTickets,
        Boolean active) {
}
