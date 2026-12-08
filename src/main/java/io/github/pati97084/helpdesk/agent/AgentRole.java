package io.github.pati97084.helpdesk.agent;

public enum AgentRole {
    /** Works tickets. */
    AGENT,
    /** Can also reassign tickets within their team and close tickets directly. */
    LEAD,
    /** Full access. */
    ADMIN;

    public boolean canManageAssignments() {
        return this == LEAD || this == ADMIN;
    }
}
