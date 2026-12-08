package io.github.pati97084.helpdesk.macro;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MacroRepository extends JpaRepository<Macro, Long> {

    boolean existsByNameIgnoreCase(String name);

    List<Macro> findByActiveTrueOrderByNameAsc();
}
