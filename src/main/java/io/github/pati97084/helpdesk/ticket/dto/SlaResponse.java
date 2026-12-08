package io.github.pati97084.helpdesk.ticket.dto;

import java.time.Instant;

/**
 * @param paused true while the ticket waits on the customer or a third party
 * @param resolutionMinutesUsed business minutes counted towards the resolution target so far
 */
public record SlaResponse(
        Instant firstResponseDueAt,
        Instant firstRespondedAt,
        boolean firstResponseBreached,
        Instant resolutionDueAt,
        boolean resolutionBreached,
        boolean paused,
        long resolutionMinutesUsed) {
}
