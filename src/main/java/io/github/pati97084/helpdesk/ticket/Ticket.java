package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.agent.Agent;
import io.github.pati97084.helpdesk.common.BusinessRuleException;
import io.github.pati97084.helpdesk.customer.Customer;
import io.github.pati97084.helpdesk.sla.BusinessCalendar;
import io.github.pati97084.helpdesk.sla.SlaTarget;
import io.github.pati97084.helpdesk.team.Team;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * A support ticket and its SLA clock.
 *
 * <p>Two targets are tracked, both in business time from {@link #getCreatedAt() creation}:
 * the first public agent reply, and resolution. The resolution clock stops while the
 * ticket waits on the customer or a third party ({@link TicketStatus#isSlaPaused()});
 * paused business time is accumulated in {@code slaPausedSeconds} and pushes the
 * resolution due date back when work resumes.
 */
@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, length = 10_000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketChannel channel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private Agent assignee;

    @ElementCollection
    @CollectionTable(name = "ticket_tags", joinColumns = @JoinColumn(name = "ticket_id"))
    @Column(name = "tag", length = 40)
    private Set<String> tags = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "first_response_due_at", nullable = false)
    private Instant firstResponseDueAt;

    @Column(name = "resolution_due_at", nullable = false)
    private Instant resolutionDueAt;

    @Column(name = "first_responded_at")
    private Instant firstRespondedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    /** Start of the current pause, or null while the clock is running. */
    @Column(name = "sla_paused_at")
    private Instant slaPausedAt;

    /** Business time spent in completed pauses. */
    @Column(name = "sla_paused_seconds", nullable = false)
    private long slaPausedSeconds;

    @Column(name = "first_response_breached", nullable = false)
    private boolean firstResponseBreached;

    @Column(name = "resolution_breached", nullable = false)
    private boolean resolutionBreached;

    @Version
    private long version;

    protected Ticket() {
    }

    public Ticket(String subject, String description, TicketPriority priority, TicketChannel channel,
                  Customer customer, Team team, SlaTarget target, BusinessCalendar calendar, Instant now) {
        this.subject = subject;
        this.description = description;
        this.priority = priority;
        this.channel = channel;
        this.customer = customer;
        this.team = team;
        this.status = TicketStatus.NEW;
        this.createdAt = now;
        this.updatedAt = now;
        scheduleSla(target, calendar);
    }

    // ---- SLA ----

    private void scheduleSla(SlaTarget target, BusinessCalendar calendar) {
        firstResponseDueAt = calendar.plusBusinessTime(createdAt, target.firstResponse());
        resolutionDueAt = calendar.plusBusinessTime(createdAt,
                target.resolution().plusSeconds(slaPausedSeconds));
    }

    /** Business time the team has used towards resolution so far, excluding pauses. */
    public Duration resolutionTimeUsed(BusinessCalendar calendar, Instant now) {
        Instant clockStoppedAt = slaPausedAt != null ? slaPausedAt : now;
        return calendar.businessTimeBetween(createdAt, clockStoppedAt).minusSeconds(slaPausedSeconds);
    }

    public void recordFirstResponse(Instant now) {
        if (firstRespondedAt != null) {
            return;
        }
        firstRespondedAt = now;
        if (now.isAfter(firstResponseDueAt)) {
            firstResponseBreached = true;
        }
        touch(now);
    }

    /** Flags an overdue first response. Returns true if the flag was newly set. */
    public boolean markFirstResponseBreached() {
        if (firstResponseBreached || firstRespondedAt != null) {
            return false;
        }
        firstResponseBreached = true;
        return true;
    }

    /** Flags an overdue resolution. Returns true if the flag was newly set. */
    public boolean markResolutionBreached() {
        if (resolutionBreached || !status.isActive()) {
            return false;
        }
        resolutionBreached = true;
        return true;
    }

    // ---- workflow ----

    /**
     * Moves the ticket through its lifecycle, pausing or resuming the SLA clock.
     *
     * @throws BusinessRuleException if the transition is not allowed
     */
    public void changeStatus(TicketStatus target, SlaTarget sla, BusinessCalendar calendar, Instant now) {
        if (!status.canMoveTo(target)) {
            throw new BusinessRuleException("A " + status + " ticket cannot be moved to " + target);
        }
        boolean wasPaused = status.isSlaPaused();
        boolean willPause = target.isSlaPaused();

        if (!wasPaused && willPause) {
            slaPausedAt = now;
        } else if (wasPaused && !willPause && slaPausedAt != null) {
            slaPausedSeconds += calendar.businessTimeBetween(slaPausedAt, now).getSeconds();
            slaPausedAt = null;
            scheduleSla(sla, calendar);
        }

        if (target == TicketStatus.RESOLVED) {
            resolvedAt = now;
            if (resolutionTimeUsed(calendar, now).compareTo(sla.resolution()) > 0) {
                resolutionBreached = true;
            }
        } else if (target == TicketStatus.OPEN && status == TicketStatus.RESOLVED) {
            resolvedAt = null;
        } else if (target == TicketStatus.CLOSED) {
            closedAt = now;
        }

        status = target;
        touch(now);
    }

    /** Changing priority re-plans both due dates from the creation time. */
    public void changePriority(TicketPriority newPriority, SlaTarget sla, BusinessCalendar calendar, Instant now) {
        requireNotClosed();
        this.priority = newPriority;
        scheduleSla(sla, calendar);
        touch(now);
    }

    public void assignTo(Agent agent, Instant now) {
        requireNotClosed();
        this.assignee = agent;
        touch(now);
    }

    public void unassign(Instant now) {
        requireNotClosed();
        this.assignee = null;
        touch(now);
    }

    public void moveToTeam(Team newTeam, Instant now) {
        requireNotClosed();
        this.team = newTeam;
        touch(now);
    }

    public void changeSubject(String newSubject, Instant now) {
        requireNotClosed();
        this.subject = newSubject;
        touch(now);
    }

    public void replaceTags(Collection<String> newTags, Instant now) {
        requireNotClosed();
        tags.clear();
        tags.addAll(newTags);
        touch(now);
    }

    public void touch(Instant now) {
        this.updatedAt = now;
    }

    public boolean isAssigned() {
        return assignee != null;
    }

    private void requireNotClosed() {
        if (status == TicketStatus.CLOSED) {
            throw new BusinessRuleException("Closed tickets cannot be changed");
        }
    }

    // ---- accessors ----

    public Long getId() {
        return id;
    }

    public String getSubject() {
        return subject;
    }

    public String getDescription() {
        return description;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public TicketChannel getChannel() {
        return channel;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Team getTeam() {
        return team;
    }

    public Agent getAssignee() {
        return assignee;
    }

    public Set<String> getTags() {
        return Set.copyOf(tags);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getFirstResponseDueAt() {
        return firstResponseDueAt;
    }

    public Instant getResolutionDueAt() {
        return resolutionDueAt;
    }

    public Instant getFirstRespondedAt() {
        return firstRespondedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public Instant getSlaPausedAt() {
        return slaPausedAt;
    }

    public long getSlaPausedSeconds() {
        return slaPausedSeconds;
    }

    public boolean isFirstResponseBreached() {
        return firstResponseBreached;
    }

    public boolean isResolutionBreached() {
        return resolutionBreached;
    }
}
