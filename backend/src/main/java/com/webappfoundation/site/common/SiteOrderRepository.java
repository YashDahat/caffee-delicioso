package com.webappfoundation.site.common;

import com.webappfoundation.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Read-only lookups over the fenced Order entity for the cafe's details linking (separate from OrderRepository). */
public interface SiteOrderRepository extends JpaRepository<Order, Long> {

    @Query("select o from Order o join o.adjustments a where a.connectorId = :connectorId and a.code = :code")
    List<Order> findByAdjustmentCode(@Param("connectorId") String connectorId, @Param("code") String code);
}
