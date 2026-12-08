package io.github.pati97084.helpdesk.customer;

import io.github.pati97084.helpdesk.common.ConflictException;
import io.github.pati97084.helpdesk.common.NotFoundException;
import io.github.pati97084.helpdesk.common.PageResponse;
import java.time.Clock;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CustomerService {

    private static final int MAX_PAGE_SIZE = 100;

    private final CustomerRepository customers;
    private final Clock clock;

    public CustomerService(CustomerRepository customers, Clock clock) {
        this.customers = customers;
        this.clock = clock;
    }

    public CustomerResponse create(CreateCustomerRequest request) {
        String email = normalizeEmail(request.email());
        if (customers.findByEmailIgnoreCase(email).isPresent()) {
            throw new ConflictException("A customer with e-mail " + email + " already exists");
        }
        return CustomerResponse.from(customers.save(
                new Customer(email, request.name().strip(), blankToNull(request.organization()), clock.instant())));
    }

    /**
     * Returns the customer with this e-mail address, creating one on first contact.
     * Existing customers keep their stored name.
     */
    public Customer findOrCreate(String email, String name, String organization) {
        String normalized = normalizeEmail(email);
        return customers.findByEmailIgnoreCase(normalized)
                .orElseGet(() -> customers.save(
                        new Customer(normalized, name.strip(), blankToNull(organization), clock.instant())));
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(Long customerId) {
        return CustomerResponse.from(require(customerId));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(String query, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by("name", "id"));
        Page<Customer> result = query == null || query.isBlank()
                ? customers.findAll(pageable)
                : customers.search("%" + query.strip().toLowerCase(Locale.ROOT) + "%", pageable);
        return PageResponse.from(result, CustomerResponse::from);
    }

    @Transactional(readOnly = true)
    public Customer require(Long customerId) {
        return customers.findById(customerId).orElseThrow(() -> new NotFoundException("Customer", customerId));
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
