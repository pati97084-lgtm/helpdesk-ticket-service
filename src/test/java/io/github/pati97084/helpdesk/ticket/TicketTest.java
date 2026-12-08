package io.github.pati97084.helpdesk.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.customer.Customer;
import io.github.pati97084.helpdesk.sla.BusinessCalendar;
import io.github.pati97084.helpdesk.sla.SlaPolicy;
import io.github.pati97084.helpdesk.sla.SlaTarget;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * SLA behaviour on a Monday-to-Friday 09:00-17:00 London calendar. Normal priority
 * allows 4 business hours to first response and 24 to resolution.
 */
class TicketTest {

    private static final Instant MONDAY_10AM = Instant.parse("2027-03-01T10:00:00Z");

    private final BusinessCalendar calendar = BusinessCalendar.standard(ZoneId.of("Europe/London"));
    private final SlaPolicy policy = SlaPolicy.defaults();
    private final SlaTarget normal = policy.targetFor(TicketPriority.NORMAL);
    private final Customer customer = new Customer("ann@example.com", "Ann", null, MONDAY_10AM);

    private Ticket newTicket() {
        return new Ticket("Cannot log in", "Password reset mail never arrives", TicketPriority.NORMAL,
                TicketChannel.EMAIL, customer, null, normal, calendar, MONDAY_10AM);
    }

    private void move(Ticket ticket, TicketStatus status, String at) {
        ticket.changeStatus(status, normal, calendar, Instant.parse(at));
    }

    @Test
    void dueDatesAreCountedInBusinessHours() {
        Ticket ticket = newTicket();

        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.NEW);
        assertThat(ticket.getFirstResponseDueAt()).isEqualTo(Instant.parse("2027-03-01T14:00:00Z"));
        // 7h Monday + 8h Tuesday + 8h Wednesday + 1h Thursday
        assertThat(ticket.getResolutionDueAt()).isEqualTo(Instant.parse("2027-03-04T10:00:00Z"));
    }

    @Test
    void firstResponseWithinTargetIsNotABreach() {
        Ticket ticket = newTicket();

        ticket.recordFirstResponse(Instant.parse("2027-03-01T13:59:00Z"));
        ticket.recordFirstResponse(Instant.parse("2027-03-02T15:00:00Z"));

        assertThat(ticket.getFirstRespondedAt()).isEqualTo(Instant.parse("2027-03-01T13:59:00Z"));
        assertThat(ticket.isFirstResponseBreached()).isFalse();
        assertThat(ticket.markFirstResponseBreached()).isFalse();
    }

    @Test
    void lateFirstResponseIsABreach() {
        Ticket ticket = newTicket();

        ticket.recordFirstResponse(Instant.parse("2027-03-01T15:00:00Z"));

        assertThat(ticket.isFirstResponseBreached()).isTrue();
    }

    @Test
    void waitingOnTheCustomerPausesTheResolutionClock() {
        Ticket ticket = newTicket();
        move(ticket, TicketStatus.OPEN, "2027-03-01T10:00:00Z");
        move(ticket, TicketStatus.PENDING, "2027-03-01T12:00:00Z");

        assertThat(ticket.getSlaPausedAt()).isEqualTo(Instant.parse("2027-03-01T12:00:00Z"));

        move(ticket, TicketStatus.OPEN, "2027-03-02T12:00:00Z");

        // Paused for 5h on Monday and 3h on Tuesday, so the due date moves 8 business hours.
        assertThat(ticket.getSlaPausedAt()).isNull();
        assertThat(ticket.getSlaPausedSeconds()).isEqualTo(Duration.ofHours(8).toSeconds());
        assertThat(ticket.getResolutionDueAt()).isEqualTo(Instant.parse("2027-03-05T10:00:00Z"));
        assertThat(ticket.getFirstResponseDueAt()).isEqualTo(Instant.parse("2027-03-01T14:00:00Z"));
    }

    @Test
    void resolvingLateIsABreach() {
        Ticket ticket = newTicket();
        move(ticket, TicketStatus.OPEN, "2027-03-01T10:00:00Z");

        move(ticket, TicketStatus.RESOLVED, "2027-03-04T11:00:00Z");

        assertThat(ticket.getResolvedAt()).isEqualTo(Instant.parse("2027-03-04T11:00:00Z"));
        assertThat(ticket.isResolutionBreached()).isTrue();
    }

    @Test
    void timeSpentWaitingDoesNotCountWhenResolving() {
        Ticket ticket = newTicket();
        move(ticket, TicketStatus.OPEN, "2027-03-01T10:00:00Z");
        move(ticket, TicketStatus.PENDING, "2027-03-01T11:00:00Z");

        move(ticket, TicketStatus.RESOLVED, "2027-03-05T16:00:00Z");

        assertThat(ticket.resolutionTimeUsed(calendar, Instant.parse("2027-03-05T16:00:00Z")))
                .isEqualTo(Duration.ofHours(1));
        assertThat(ticket.isResolutionBreached()).isFalse();
    }

    @Test
    void reopeningClearsTheResolutionTimeAndResumesTheClock() {
        Ticket ticket = newTicket();
        move(ticket, TicketStatus.OPEN, "2027-03-01T10:00:00Z");
        move(ticket, TicketStatus.RESOLVED, "2027-03-01T11:00:00Z");

        move(ticket, TicketStatus.OPEN, "2027-03-02T11:00:00Z");

        assertThat(ticket.getResolvedAt()).isNull();
        // Resolved for 6h on Monday and 2h on Tuesday.
        assertThat(ticket.getSlaPausedSeconds()).isEqualTo(Duration.ofHours(8).toSeconds());
    }

    @Test
    void raisingPriorityTightensTheDueDates() {
        Ticket ticket = newTicket();

        ticket.changePriority(TicketPriority.URGENT, policy.targetFor(TicketPriority.URGENT), calendar,
                Instant.parse("2027-03-01T10:30:00Z"));

        assertThat(ticket.getPriority()).isEqualTo(TicketPriority.URGENT);
        assertThat(ticket.getFirstResponseDueAt()).isEqualTo(Instant.parse("2027-03-01T11:00:00Z"));
        assertThat(ticket.getResolutionDueAt()).isEqualTo(Instant.parse("2027-03-01T14:00:00Z"));
    }

    @Test
    void rejectsInvalidTransitionsAndChangesToClosedTickets() {
        Ticket ticket = newTicket();
        move(ticket, TicketStatus.CLOSED, "2027-03-01T10:05:00Z");

        assertThat(ticket.getClosedAt()).isEqualTo(Instant.parse("2027-03-01T10:05:00Z"));
        assertThatThrownBy(() -> move(ticket, TicketStatus.OPEN, "2027-03-01T10:06:00Z"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A CLOSED ticket cannot be moved to OPEN");
        assertThatThrownBy(() -> ticket.replaceTags(List.of("vip"), Instant.parse("2027-03-01T10:06:00Z")))
                .hasMessage("Closed tickets cannot be changed");
    }

    @Test
    void breachFlagsAreOnlySetOnce() {
        Ticket ticket = newTicket();

        assertThat(ticket.markFirstResponseBreached()).isTrue();
        assertThat(ticket.markFirstResponseBreached()).isFalse();
        assertThat(ticket.markResolutionBreached()).isTrue();
        assertThat(ticket.markResolutionBreached()).isFalse();
    }
}
