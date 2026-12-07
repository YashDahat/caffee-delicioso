package com.webappfoundation.site.orderahead;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MenuItemFlagsRepository extends JpaRepository<MenuItemFlags, Long> {

    Optional<MenuItemFlags> findByProductId(Long productId);

    List<MenuItemFlags> findByProductIdIn(Collection<Long> productIds);
}
