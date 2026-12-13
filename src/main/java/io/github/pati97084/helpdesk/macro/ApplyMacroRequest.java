package io.github.pati97084.helpdesk.macro;

import jakarta.validation.constraints.NotNull;

/** @param agentId the agent replying; the macro's text is posted in their name */
public record ApplyMacroRequest(@NotNull Long agentId) {
}
