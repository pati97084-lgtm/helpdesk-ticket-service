package io.github.pati97084.helpdesk.ticket.dto;

import io.github.pati97084.helpdesk.ticket.TicketEvent;
import io.github.pati97084.helpdesk.ticket.TicketEventType;
import java.time.Instant;

public record EventResponse(
        Long id,
        TicketEventType type,
        String oldValue,
        String newValue,
        Long actorAgentId,
        String actorName,
        Instant occurredAt) {

    public static EventResponse from(TicketEvent event) {
        return new EventResponse(
                event.getId(),
                event.getType(),
                event.getOldValue(),
                event.getNewValue(),
                event.getActor() == null ? null : event.getActor().getId(),
                event.getActor() == null ? "system" : event.getActor().getDisplayName(),
                event.getOccurredAt());
    }
}
