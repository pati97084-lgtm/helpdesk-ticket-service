package io.github.pati97084.helpdesk.ticket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Customer details for tickets from people who may not be registered yet. */
public record NewCustomer(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 120) String organization) {
}
