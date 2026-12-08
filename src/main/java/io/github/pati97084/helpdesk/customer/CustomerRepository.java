package io.github.pati97084.helpdesk.customer;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByEmailIgnoreCase(String email);

    @Query("""
            select c from Customer c
             where lower(c.email) like :pattern
                or lower(c.name) like :pattern
                or lower(coalesce(c.organization, '')) like :pattern
            """)
    Page<Customer> search(@Param("pattern") String pattern, Pageable pageable);
}
