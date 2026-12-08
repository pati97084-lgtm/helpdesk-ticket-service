package io.github.pati97084.helpdesk.satisfaction;

import java.time.Instant;

public record SatisfactionResponse(
        String ticketReference,
        int score,
        String comment,
        Long agentId,
        String agentName,
        Instant createdAt) {
}
