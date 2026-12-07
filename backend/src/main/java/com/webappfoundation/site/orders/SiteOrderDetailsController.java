package com.webappfoundation.site.orders;

import com.webappfoundation.exception.ResourceNotFoundException;
import com.webappfoundation.model.Order;
import com.webappfoundation.repository.OrderRepository;
import com.webappfoundation.security.CurrentUser;
import com.webappfoundation.site.booking.BookingService;
import com.webappfoundation.site.common.SiteConstants;
import com.webappfoundation.site.common.SiteValidation;
import com.webappfoundation.site.group.GroupRequestService;
import com.webappfoundation.site.orderahead.OrderAheadService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The cafe-specific details of one order (booking / pickup / group request incl. quote). Owner or admin. */
@RestController
public class SiteOrderDetailsController {

    private final OrderRepository orderRepository;
    private final BookingService bookingService;
    private final OrderAheadService orderAheadService;
    private final GroupRequestService groupRequestService;

    public SiteOrderDetailsController(OrderRepository orderRepository, BookingService bookingService,
                                      OrderAheadService orderAheadService, GroupRequestService groupRequestService) {
        this.orderRepository = orderRepository;
        this.bookingService = bookingService;
        this.orderAheadService = orderAheadService;
        this.groupRequestService = groupRequestService;
    }

    @GetMapping("/api/v1/site/orders/{orderId}/details")
    public OrderDetailsView mine(@CurrentUser Integer userId, @PathVariable Long orderId) {
        SiteValidation.requireUser(userId);
        Order order = load(orderId);
        if (!userId.equals(order.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your order");
        }
        return view(order);
    }

    @GetMapping("/api/v1/admin/site/orders/{orderId}/details")
    public OrderDetailsView admin(@PathVariable Long orderId) {
        return view(load(orderId));
    }

    private Order load(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
    }

    private OrderDetailsView view(Order order) {
        String wf = order.getWorkflowCode();
        BookingService.BookingView booking = null;
        OrderAheadService.PickupView pickup = null;
        GroupRequestService.GroupView group = null;
        String kind = "OTHER";
        if (SiteConstants.WF_TABLE_BOOKING.equals(wf)) {
            kind = "BOOKING";
            booking = bookingService.forOrder(order).map(bookingService::view).orElse(null);
        } else if (SiteConstants.WF_ORDER_AHEAD.equals(wf)) {
            kind = "ORDER_AHEAD";
            pickup = orderAheadService.forOrder(order).map(orderAheadService::view).orElse(null);
        } else if (SiteConstants.WF_GROUP_REQUEST.equals(wf)) {
            kind = "GROUP_REQUEST";
            group = groupRequestService.forOrder(order).map(groupRequestService::view).orElse(null);
        }
        return new OrderDetailsView(order.getId(), order.getOrderNumber(), wf, order.getCurrentStageCode(), kind,
                booking, pickup, group);
    }

    public record OrderDetailsView(Long orderId, String orderNumber, String workflowCode, String stageCode, String kind,
                                   BookingService.BookingView booking, OrderAheadService.PickupView pickup,
                                   GroupRequestService.GroupView group) {
    }
}
