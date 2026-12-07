package com.webappfoundation.site.booking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SeatingOptionRepository extends JpaRepository<SeatingOption, Long> {

    Optional<SeatingOption> findByCode(String code);

    boolean existsByCode(String code);

    List<SeatingOption> findByActiveTrueOrderBySortOrderAsc();

    List<SeatingOption> findAllByOrderBySortOrderAsc();

    List<SeatingOption> findByIdIn(Collection<Long> ids);
}
