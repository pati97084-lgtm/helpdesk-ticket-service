package io.github.pati97084.helpdesk.ticket;

import org.springframework.data.domain.Sort;

public enum TicketSort {
    NEWEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
    OLDEST(Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))),
    RECENTLY_UPDATED(Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"))),
    DUE_SOONEST(Sort.by(Sort.Order.asc("resolutionDueAt"), Sort.Order.asc("id")));

    private final Sort sort;

    TicketSort(Sort sort) {
        this.sort = sort;
    }

    public Sort sort() {
        return sort;
    }
}
