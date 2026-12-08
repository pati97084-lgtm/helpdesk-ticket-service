package io.github.pati97084.helpdesk.sla;

/**
 * What one run of the SLA sweep changed.
 */
public record SweepResult(int firstResponseBreaches, int resolutionBreaches, int autoClosed) {

    public boolean hasChanges() {
        return firstResponseBreaches > 0 || resolutionBreaches > 0 || autoClosed > 0;
    }
}
