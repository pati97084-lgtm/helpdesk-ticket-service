package io.github.pati97084.helpdesk.macro;

import io.github.pati97084.helpdesk.ticket.TicketStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * A canned reply agents can apply to a ticket in one step: post the rendered text as a
 * public reply, add tags and optionally move the ticket to another status.
 */
@Entity
@Table(name = "macros")
public class Macro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80, unique = true)
    private String name;

    @Column(nullable = false, length = 5000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "set_status", length = 20)
    private TicketStatus setStatus;

    /** Comma-separated, already normalised. */
    @Column(name = "add_tags", length = 450)
    private String addTags;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Macro() {
    }

    public Macro(String name, String body, TicketStatus setStatus, List<String> tags, Instant now) {
        this.name = name;
        this.body = body;
        this.setStatus = setStatus;
        this.addTags = tags.isEmpty() ? null : String.join(",", tags);
        this.active = true;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void deactivate(Instant now) {
        this.active = false;
        this.updatedAt = now;
    }

    public List<String> tags() {
        return addTags == null ? List.of() : Arrays.asList(addTags.split(","));
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBody() {
        return body;
    }

    public TicketStatus getSetStatus() {
        return setStatus;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
