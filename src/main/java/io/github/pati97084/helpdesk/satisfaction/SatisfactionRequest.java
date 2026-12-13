package io.github.pati97084.helpdesk.satisfaction;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param customerId must be the customer who raised the ticket
 * @param score 1 (very dissatisfied) to 5 (very satisfied)
 */
public record SatisfactionRequest(
        @NotNull Long customerId,
        @NotNull @Min(1) @Max(5) Integer score,
        @Size(max = 2000) String comment) {
}
