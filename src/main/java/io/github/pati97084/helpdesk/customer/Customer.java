package io.github.pati97084.helpdesk.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** The person who raised a ticket. Identified by e-mail address. */
@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 120)
    private String organization;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Customer() {
    }

    public Customer(String email, String name, String organization, Instant now) {
        this.email = email;
        this.name = name;
        this.organization = organization;
        this.createdAt = now;
    }

    public void updateDetails(String newName, String newOrganization) {
        this.name = newName;
        this.organization = newOrganization;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public String getOrganization() {
        return organization;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
