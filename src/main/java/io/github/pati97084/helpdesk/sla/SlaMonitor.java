package io.github.pati97084.helpdesk.sla;

import io.github.pati97084.helpdesk.config.HelpdeskProperties;
import io.github.pati97084.helpdesk.ticket.Ticket;
import io.github.pati97084.helpdesk.ticket.TicketComment;
import io.github.pati97084.helpdesk.ticket.TicketCommentRepository;
import io.github.pati97084.helpdesk.ticket.TicketEvent;
import io.github.pati97084.helpdesk.ticket.TicketEventRepository;
import io.github.pati97084.helpdesk.ticket.TicketEventType;
import io.github.pati97084.helpdesk.ticket.TicketRepository;
import io.github.pati97084.helpdesk.ticket.TicketStatus;
import java.time.Clock;
import java.time.Instant;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds tickets that have run past their SLA targets while nobody touched them, and
 * closes resolved tickets the customer never came back to. Breaches detected when a
 * ticket is answered or resolved are flagged by {@link Ticket} itself; this sweep
 * catches the ones that are simply sitting in a queue.
 */
@Service
public class SlaMonitor {

    /** Upper bound per category and run, so one sweep never holds a huge transaction. */
    static final int BATCH_SIZE = 500;

    private final TicketRepository tickets;
    private final TicketEventRepository events;
    private final TicketCommentRepository comments;
    private final SlaPolicy slaPolicy;
    private final BusinessCalendar calendar;
    private final HelpdeskProperties properties;
    private final Clock clock;

    public SlaMonitor(TicketRepository tickets, TicketEventRepository events, TicketCommentRepository comments,
                      SlaPolicy slaPolicy, BusinessCalendar calendar, HelpdeskProperties properties, Clock clock) {
        this.tickets = tickets;
        this.events = events;
        this.comments = comments;
        this.slaPolicy = slaPolicy;
        this.calendar = calendar;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public SweepResult sweep() {
        Instant now = clock.instant();
        Pageable batch = PageRequest.of(0, BATCH_SIZE);

        int firstResponseBreaches = 0;
        for (Ticket ticket : tickets.findOverdueFirstResponses(TicketStatus.SLA_RUNNING, now, batch)) {
            if (ticket.markFirstResponseBreached()) {
                events.save(new TicketEvent(ticket, TicketEventType.FIRST_RESPONSE_BREACHED, null,
                        ticket.getFirstResponseDueAt(), null, now));
                firstResponseBreaches++;
            }
        }

        int resolutionBreaches = 0;
        for (Ticket ticket : tickets.findOverdueResolutions(TicketStatus.SLA_RUNNING, now, batch)) {
            if (ticket.markResolutionBreached()) {
                events.save(new TicketEvent(ticket, TicketEventType.RESOLUTION_BREACHED, null,
                        ticket.getResolutionDueAt(), null, now));
                resolutionBreaches++;
            }
        }

        int autoClosed = 0;
        Instant cutoff = now.minus(properties.autoCloseResolvedAfter());
        for (Ticket ticket : tickets.findByStatusAndResolvedAtBeforeOrderByResolvedAtAsc(
                TicketStatus.RESOLVED, cutoff, batch)) {
            ticket.changeStatus(TicketStatus.CLOSED, slaPolicy.targetFor(ticket.getPriority()), calendar, now);
            events.save(new TicketEvent(ticket, TicketEventType.AUTO_CLOSED, TicketStatus.RESOLVED,
                    TicketStatus.CLOSED, null, now));
            comments.save(TicketComment.system(ticket, "Closed automatically after "
                    + properties.autoCloseResolvedAfter().toDays() + " days without a reply from the customer.", now));
            autoClosed++;
        }

        return new SweepResult(firstResponseBreaches, resolutionBreaches, autoClosed);
    }
}
