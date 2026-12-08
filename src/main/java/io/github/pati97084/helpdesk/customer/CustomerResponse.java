package io.github.pati97084.helpdesk.customer;

import java.time.Instant;

public record CustomerResponse(Long id, String email, String name, String organization, Instant createdAt) {

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(customer.getId(), customer.getEmail(), customer.getName(),
                customer.getOrganization(), customer.getCreatedAt());
    }
}
