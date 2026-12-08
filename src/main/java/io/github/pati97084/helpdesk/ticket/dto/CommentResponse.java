package io.github.pati97084.helpdesk.ticket.dto;

import io.github.pati97084.helpdesk.ticket.AuthorType;
import io.github.pati97084.helpdesk.ticket.TicketComment;
import java.time.Instant;

public record CommentResponse(
        Long id,
        AuthorType authorType,
        Long authorId,
        String authorName,
        String body,
        boolean internal,
        Instant createdAt) {

    public static CommentResponse from(TicketComment comment) {
        Long authorId = null;
        String authorName = "System";
        if (comment.getAgent() != null) {
            authorId = comment.getAgent().getId();
            authorName = comment.getAgent().getDisplayName();
        } else if (comment.getCustomer() != null) {
            authorId = comment.getCustomer().getId();
            authorName = comment.getCustomer().getName();
        }
        return new CommentResponse(comment.getId(), comment.getAuthorType(), authorId, authorName,
                comment.getBody(), comment.isInternal(), comment.getCreatedAt());
    }
}
