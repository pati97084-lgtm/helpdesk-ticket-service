package io.github.pati97084.helpdesk.satisfaction;

import io.github.pati97084.helpdesk.agent.Agent;
import io.github.pati97084.helpdesk.ticket.Ticket;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * A customer's 1-5 rating of how their ticket was handled. The agent who owned the
 * ticket at the time is stored so ratings can be attributed even after reassignment.
 */
@Entity
@Table(name = "satisfaction_ratings")
public class SatisfactionRating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false, unique = true)
    private Ticket ticket;

    @Column(nullable = false)
    private int score;

    @Column(name = "comment_text", length = 2000)
    private String comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_id")
    private Agent agent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SatisfactionRating() {
    }

    public SatisfactionRating(Ticket ticket, int score, String comment, Agent agent, Instant now) {
        this.ticket = ticket;
        this.score = score;
        this.comment = comment;
        this.agent = agent;
        this.createdAt = now;
    }

    public Long getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public int getScore() {
        return score;
    }

    public String getComment() {
        return comment;
    }

    public Agent getAgent() {
        return agent;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
