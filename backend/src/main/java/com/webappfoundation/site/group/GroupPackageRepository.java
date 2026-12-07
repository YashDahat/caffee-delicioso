package com.webappfoundation.site.group;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GroupPackageRepository extends JpaRepository<GroupPackage, Long> {

    Optional<GroupPackage> findByCode(String code);

    boolean existsByCode(String code);

    List<GroupPackage> findByActiveTrueOrderBySortOrderAsc();

    List<GroupPackage> findAllByOrderBySortOrderAsc();

    List<GroupPackage> findByIdIn(Collection<Long> ids);
}
