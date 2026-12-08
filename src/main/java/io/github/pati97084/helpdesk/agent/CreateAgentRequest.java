package io.github.pati97084.helpdesk.agent;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param maxOpenTickets optional; defaults to {@link AgentService#DEFAULT_CAPACITY}
 */
public record CreateAgentRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 100) String displayName,
        @NotNull AgentRole role,
        Long teamId,
        @Min(1) @Max(500) Integer maxOpenTickets) {
}
