package io.github.pati97084.helpdesk.ticket;

public enum TicketPriority {
    LOW,
    NORMAL,
    HIGH,
    URGENT;

    public boolean isAbove(TicketPriority other) {
        return compareTo(other) > 0;
    }
}
