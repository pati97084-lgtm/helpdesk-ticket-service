package io.github.pati97084.helpdesk.satisfaction;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tickets/{reference}/satisfaction")
@Tag(name = "Customer satisfaction")
public class SatisfactionController {

    private final SatisfactionService satisfactionService;

    public SatisfactionController(SatisfactionService satisfactionService) {
        this.satisfactionService = satisfactionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Rate a resolved ticket (once, within 14 days)")
    public SatisfactionResponse rate(@PathVariable String reference, @Valid @RequestBody SatisfactionRequest request) {
        return satisfactionService.rate(reference, request);
    }

    @GetMapping
    @Operation(summary = "The customer's rating for a ticket")
    public SatisfactionResponse get(@PathVariable String reference) {
        return satisfactionService.get(reference);
    }
}
