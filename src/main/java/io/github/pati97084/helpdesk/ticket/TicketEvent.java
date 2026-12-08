package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.agent.Agent;
import jakarta.persistence.Column;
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
import java.time.Instant;

/**
 * Audit trail entry. Events are append-only and record who changed what; a null
 * agent means the change was made by the system (scheduler, auto-assignment).
 */
@Entity
@Table(name = "ticket_events")
public class TicketEvent {

    private static final int MAX_VALUE_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private TicketEventType type;

    @Column(name = "old_value", length = MAX_VALUE_LENGTH)
    private String oldValue;

    @Column(name = "new_value", length = MAX_VALUE_LENGTH)
    private String newValue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_id")
    private Agent actor;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected TicketEvent() {
    }

    public TicketEvent(Ticket ticket, TicketEventType type, Object oldValue, Object newValue, Agent actor,
                       Instant now) {
        this.ticket = ticket;
        this.type = type;
        this.oldValue = truncate(oldValue);
        this.newValue = truncate(newValue);
        this.actor = actor;
        this.occurredAt = now;
    }

    private static String truncate(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.length() <= MAX_VALUE_LENGTH ? text : text.substring(0, MAX_VALUE_LENGTH - 3) + "...";
    }

    public Long getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public TicketEventType getType() {
        return type;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public Agent getActor() {
        return actor;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
