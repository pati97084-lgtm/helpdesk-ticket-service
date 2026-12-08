package io.github.pati97084.helpdesk.ticket;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Ticket lifecycle.
 *
 * <pre>
 *   NEW --> OPEN <--> PENDING (waiting on customer)
 *            |  <--> ON_HOLD (waiting on a third party)
 *            v
 *         RESOLVED --> CLOSED
 *            |
 *            +--> OPEN (reopened)
 * </pre>
 *
 * Any non-closed ticket can be closed directly (spam, duplicates). The SLA clock is
 * paused while the ticket is waiting on someone other than the support team.
 */
public enum TicketStatus {
    NEW,
    OPEN,
    PENDING,
    ON_HOLD,
    RESOLVED,
    CLOSED;

    private static final Map<TicketStatus, Set<TicketStatus>> TRANSITIONS = Map.of(
            NEW, EnumSet.of(OPEN, PENDING, ON_HOLD, RESOLVED, CLOSED),
            OPEN, EnumSet.of(PENDING, ON_HOLD, RESOLVED, CLOSED),
            PENDING, EnumSet.of(OPEN, RESOLVED, CLOSED),
            ON_HOLD, EnumSet.of(OPEN, RESOLVED, CLOSED),
            RESOLVED, EnumSet.of(OPEN, CLOSED),
            CLOSED, EnumSet.noneOf(TicketStatus.class));

    /** Statuses that count towards an agent's workload. */
    public static final Set<TicketStatus> ACTIVE = EnumSet.of(NEW, OPEN, PENDING, ON_HOLD);

    /** Statuses in which the support team is expected to be working, so SLA clocks run. */
    public static final Set<TicketStatus> SLA_RUNNING = EnumSet.of(NEW, OPEN);

    public boolean canMoveTo(TicketStatus target) {
        return TRANSITIONS.get(this).contains(target);
    }

    public Set<TicketStatus> allowedTransitions() {
        return Set.copyOf(TRANSITIONS.get(this));
    }

    public boolean isSlaPaused() {
        return !SLA_RUNNING.contains(this);
    }

    public boolean isActive() {
        return ACTIVE.contains(this);
    }
}
