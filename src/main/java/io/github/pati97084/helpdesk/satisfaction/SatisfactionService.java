package io.github.pati97084.helpdesk.satisfaction;

import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.common.ConflictException;
import io.github.pati97084.helpdesk.common.NotFoundException;
import io.github.pati97084.helpdesk.config.HelpdeskProperties;
import io.github.pati97084.helpdesk.ticket.Ticket;
import io.github.pati97084.helpdesk.ticket.TicketEvent;
import io.github.pati97084.helpdesk.ticket.TicketEventRepository;
import io.github.pati97084.helpdesk.ticket.TicketEventType;
import io.github.pati97084.helpdesk.ticket.TicketReference;
import io.github.pati97084.helpdesk.ticket.TicketRepository;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CSAT: after a ticket is resolved the customer can rate it once, for a limited time.
 */
@Service
@Transactional
public class SatisfactionService {

    static final Duration RATING_WINDOW = Duration.ofDays(14);

    private final SatisfactionRepository ratings;
    private final TicketRepository tickets;
    private final TicketEventRepository events;
    private final HelpdeskProperties properties;
    private final Clock clock;

    public SatisfactionService(SatisfactionRepository ratings, TicketRepository tickets, TicketEventRepository events,
                               HelpdeskProperties properties, Clock clock) {
        this.ratings = ratings;
        this.tickets = tickets;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    public SatisfactionResponse rate(String reference, SatisfactionRequest request) {
        Ticket ticket = require(reference);
        Instant now = clock.instant();

        if (!ticket.getCustomer().getId().equals(request.customerId())) {
            throw new BusinessRuleException("Only the customer who raised the ticket can rate it");
        }
        boolean finished = ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED;
        if (!finished || ticket.getResolvedAt() == null) {
            throw new BusinessRuleException("Only resolved tickets can be rated");
        }
        if (now.isAfter(ticket.getResolvedAt().plus(RATING_WINDOW))) {
            throw new BusinessRuleException("Ratings must be given within " + RATING_WINDOW.toDays()
                    + " days of resolution");
        }
        if (ratings.existsByTicketId(ticket.getId())) {
            throw new ConflictException("Ticket " + reference(ticket) + " has already been rated");
        }

        String comment = request.comment() == null || request.comment().isBlank() ? null : request.comment().strip();
        SatisfactionRating rating = ratings.save(
                new SatisfactionRating(ticket, request.score(), comment, ticket.getAssignee(), now));
        events.save(new TicketEvent(ticket, TicketEventType.SATISFACTION_RATED, null, request.score(), null, now));
        return toResponse(rating);
    }

    @Transactional(readOnly = true)
    public SatisfactionResponse get(String reference) {
        Ticket ticket = require(reference);
        return ratings.findByTicketId(ticket.getId())
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Rating for ticket", reference));
    }

    private SatisfactionResponse toResponse(SatisfactionRating rating) {
        return new SatisfactionResponse(
                reference(rating.getTicket()),
                rating.getScore(),
                rating.getComment(),
                rating.getAgent() == null ? null : rating.getAgent().getId(),
                rating.getAgent() == null ? null : rating.getAgent().getDisplayName(),
                rating.getCreatedAt());
    }

    private Ticket require(String reference) {
        long id = TicketReference.parse(properties.ticketPrefix(), reference);
        return tickets.findById(id).orElseThrow(() -> new NotFoundException("Ticket", reference));
    }

    private String reference(Ticket ticket) {
        return TicketReference.format(properties.ticketPrefix(), ticket.getId());
    }
}
