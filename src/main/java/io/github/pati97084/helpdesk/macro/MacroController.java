package io.github.pati97084.helpdesk.macro;

import io.github.pati97084.helpdesk.ticket.dto.TicketResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Macros", description = "Canned replies")
public class MacroController {

    private final MacroService macroService;

    public MacroController(MacroService macroService) {
        this.macroService = macroService;
    }

    @PostMapping("/api/macros")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a macro")
    public MacroResponse create(@Valid @RequestBody CreateMacroRequest request) {
        return macroService.create(request);
    }

    @GetMapping("/api/macros")
    @Operation(summary = "Active macros, by name")
    public List<MacroResponse> list() {
        return macroService.listActive();
    }

    @PostMapping("/api/macros/{macroId}/deactivate")
    @Operation(summary = "Retire a macro")
    public MacroResponse deactivate(@PathVariable Long macroId) {
        return macroService.deactivate(macroId);
    }

    @PostMapping("/api/tickets/{reference}/macros/{macroId}")
    @Operation(summary = "Reply with a macro, add its tags and apply its status change")
    public TicketResponse apply(@PathVariable String reference, @PathVariable Long macroId,
                                @Valid @RequestBody ApplyMacroRequest request) {
        return macroService.apply(reference, macroId, request);
    }
}
