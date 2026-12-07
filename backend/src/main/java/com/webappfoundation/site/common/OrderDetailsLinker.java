package com.webappfoundation.site.common;

import com.webappfoundation.model.Order;
import com.webappfoundation.model.OrderAdjustment;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Links a prepared details row to its order. The details token rides the order as a ₹0 OrderAdjustment
 * contributed by the {@code delicioso.details} checkout connector, so the order can always be found by token.
 */
@Service
public class OrderDetailsLinker {

    private final SiteOrderRepository siteOrderRepository;

    public OrderDetailsLinker(SiteOrderRepository siteOrderRepository) {
        this.siteOrderRepository = siteOrderRepository;
    }

    public Optional<Order> orderForToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return siteOrderRepository.findByAdjustmentCode(SiteConstants.DETAILS_CONNECTOR_ID, token).stream().findFirst();
    }

    public Optional<Order> order(Long orderId) {
        return orderId == null ? Optional.empty() : siteOrderRepository.findById(orderId);
    }

    /** The details token (with the given prefix) carried on an order, or null. */
    public static String tokenOf(Order order, String prefix) {
        if (order == null || order.getAdjustments() == null) {
            return null;
        }
        return order.getAdjustments().stream()
                .filter(a -> SiteConstants.DETAILS_CONNECTOR_ID.equals(a.getConnectorId()))
                .map(OrderAdjustment::getCode)
                .filter(c -> c != null && c.startsWith(prefix))
                .findFirst().orElse(null);
    }
}
