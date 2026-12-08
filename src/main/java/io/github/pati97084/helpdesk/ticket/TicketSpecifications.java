package io.github.pati97084.helpdesk.ticket;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

final class TicketSpecifications {

    private TicketSpecifications() {
    }

    static Specification<Ticket> matching(TicketSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (criteria.status() != null && !criteria.status().isEmpty()) {
                predicates.add(root.get("status").in(criteria.status()));
            }
            if (criteria.priority() != null && !criteria.priority().isEmpty()) {
                predicates.add(root.get("priority").in(criteria.priority()));
            }
            if (criteria.assigneeId() != null) {
                predicates.add(cb.equal(root.get("assignee").get("id"), criteria.assigneeId()));
            }
            if (Boolean.TRUE.equals(criteria.unassigned())) {
                predicates.add(cb.isNull(root.get("assignee")));
            }
            if (criteria.teamId() != null) {
                predicates.add(cb.equal(root.get("team").get("id"), criteria.teamId()));
            }
            if (criteria.customerId() != null) {
                predicates.add(cb.equal(root.get("customer").get("id"), criteria.customerId()));
            }
            if (hasText(criteria.tag())) {
                Join<Ticket, String> tags = root.join("tags");
                predicates.add(cb.equal(tags, criteria.tag().strip().toLowerCase(Locale.ROOT)));
                query.distinct(true);
            }
            if (hasText(criteria.q())) {
                String pattern = "%" + criteria.q().strip().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("subject")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)));
            }
            if (criteria.breached() != null) {
                Predicate anyBreach = cb.or(
                        cb.isTrue(root.get("firstResponseBreached")),
                        cb.isTrue(root.get("resolutionBreached")));
                predicates.add(criteria.breached() ? anyBreach : cb.not(anyBreach));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
