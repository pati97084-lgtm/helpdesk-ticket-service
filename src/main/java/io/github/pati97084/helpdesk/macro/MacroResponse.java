package io.github.pati97084.helpdesk.macro;

import io.github.pati97084.helpdesk.ticket.TicketStatus;
import java.time.Instant;
import java.util.List;

public record MacroResponse(
        Long id,
        String name,
        String body,
        TicketStatus setStatus,
        List<String> addTags,
        boolean active,
        Instant createdAt) {

    public static MacroResponse from(Macro macro) {
        return new MacroResponse(macro.getId(), macro.getName(), macro.getBody(), macro.getSetStatus(),
                macro.tags(), macro.isActive(), macro.getCreatedAt());
    }
}
