package io.github.pati97084.helpdesk.ticket;

import io.github.pati97084.helpdesk.agent.Agent;
import io.github.pati97084.helpdesk.customer.Customer;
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
 * A message on a ticket. Internal notes are visible to agents only.
 */
@Entity
@Table(name = "ticket_comments")
public class TicketComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_type", nullable = false, length = 20)
    private AuthorType authorType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_id")
    private Agent agent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Column(nullable = false, length = 10_000)
    private String body;

    @Column(name = "internal_note", nullable = false)
    private boolean internal;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TicketComment() {
    }

    private TicketComment(Ticket ticket, AuthorType authorType, Agent agent, Customer customer, String body,
                          boolean internal, Instant now) {
        this.ticket = ticket;
        this.authorType = authorType;
        this.agent = agent;
        this.customer = customer;
        this.body = body;
        this.internal = internal;
        this.createdAt = now;
    }

    public static TicketComment byAgent(Ticket ticket, Agent agent, String body, boolean internal, Instant now) {
        return new TicketComment(ticket, AuthorType.AGENT, agent, null, body, internal, now);
    }

    public static TicketComment byCustomer(Ticket ticket, Customer customer, String body, Instant now) {
        return new TicketComment(ticket, AuthorType.CUSTOMER, null, customer, body, false, now);
    }

    /** Automated notes, e.g. when a ticket is closed by the system. Always internal. */
    public static TicketComment system(Ticket ticket, String body, Instant now) {
        return new TicketComment(ticket, AuthorType.SYSTEM, null, null, body, true, now);
    }

    public Long getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public AuthorType getAuthorType() {
        return authorType;
    }

    public Agent getAgent() {
        return agent;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getBody() {
        return body;
    }

    public boolean isInternal() {
        return internal;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
