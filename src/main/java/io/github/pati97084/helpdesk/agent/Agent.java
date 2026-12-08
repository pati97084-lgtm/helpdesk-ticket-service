package io.github.pati97084.helpdesk.agent;

import io.github.pati97084.helpdesk.team.Team;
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
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "agents")
public class Agent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "agent_role", nullable = false, length = 20)
    private AgentRole role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @Column(nullable = false)
    private boolean active;

    /** Upper bound used by automatic assignment; manual assignment may exceed it. */
    @Column(name = "max_open_tickets", nullable = false)
    private int maxOpenTickets;

    @Column(name = "last_assigned_at")
    private Instant lastAssignedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected Agent() {
    }

    public Agent(String email, String displayName, AgentRole role, Team team, int maxOpenTickets, Instant now) {
        this.email = email;
        this.displayName = displayName;
        this.role = role;
        this.team = team;
        this.maxOpenTickets = maxOpenTickets;
        this.active = true;
        this.createdAt = now;
    }

    public boolean belongsTo(Team candidate) {
        return team != null && candidate != null && team.getId().equals(candidate.getId());
    }

    public void rename(String newDisplayName) {
        this.displayName = newDisplayName;
    }

    public void changeRole(AgentRole newRole) {
        this.role = newRole;
    }

    public void moveToTeam(Team newTeam) {
        this.team = newTeam;
    }

    public void changeCapacity(int newMaxOpenTickets) {
        this.maxOpenTickets = newMaxOpenTickets;
    }

    public void setActive(boolean newActive) {
        this.active = newActive;
    }

    public void recordAssignment(Instant now) {
        this.lastAssignedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public AgentRole getRole() {
        return role;
    }

    public Team getTeam() {
        return team;
    }

    public boolean isActive() {
        return active;
    }

    public int getMaxOpenTickets() {
        return maxOpenTickets;
    }

    public Instant getLastAssignedAt() {
        return lastAssignedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
