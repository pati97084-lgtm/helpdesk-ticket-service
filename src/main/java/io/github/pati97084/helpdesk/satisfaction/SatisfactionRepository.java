package io.github.pati97084.helpdesk.satisfaction;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SatisfactionRepository extends JpaRepository<SatisfactionRating, Long> {

    boolean existsByTicketId(Long ticketId);

    Optional<SatisfactionRating> findByTicketId(Long ticketId);

    /** {@code [score, count]} for ratings given in the period. */
    @Query("""
            select s.score, count(s) from SatisfactionRating s
             where s.createdAt >= :from and s.createdAt < :to
             group by s.score
            """)
    List<Object[]> countByScore(@Param("from") Instant from, @Param("to") Instant to);
}
