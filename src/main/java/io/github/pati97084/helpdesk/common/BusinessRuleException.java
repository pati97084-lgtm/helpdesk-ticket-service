package io.github.pati97084.helpdesk.common;

/** A well-formed request that the ticket workflow does not allow. Mapped to HTTP 422. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
