package com.webappfoundation.site.connector;

import com.webappfoundation.catalog.CatalogService;
import com.webappfoundation.connector.CheckoutContext;
import com.webappfoundation.connector.ConnectorAction;
import com.webappfoundation.connector.ConnectorCategory;
import com.webappfoundation.connector.OrderItemSnapshot;
import com.webappfoundation.connector.QuoteConnector;
import com.webappfoundation.connector.QuoteOption;
import com.webappfoundation.dto.CatalogItemDto;
import com.webappfoundation.service.ConnectorConfigService;
import com.webappfoundation.service.WorkflowService;
import com.webappfoundation.site.booking.BookingService;
import com.webappfoundation.site.common.SiteConstants;
import com.webappfoundation.site.common.SiteValidation;
import com.webappfoundation.site.group.GroupRequestService;
import com.webappfoundation.site.orderahead.OrderAheadService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checkout seam for the cafe's extra order details. The client prepares details first (booking slot, pickup
 * time, group request) and sends the returned token as {@code connectorSelections["delicioso.details"]} when
 * placing the order. Inside {@code OrderService.placeOrder}'s transaction this connector re-validates the details
 * (capacity, hours, ownership, cart match) — a failure rejects the order — marks them placed, and returns a ₹0
 * option whose code is the token, so the token rides the order as an OrderAdjustment (label = readable summary
 * that staff also see on the board detail sheet).
 */
@Component
public class DeliciosoDetailsConnector implements QuoteConnector {

    private final BookingService bookingService;
    private final OrderAheadService orderAheadService;
    private final GroupRequestService groupRequestService;
    private final ConnectorConfigService configService;
    private final CatalogService catalogService;
    private final WorkflowService workflowService;

    public DeliciosoDetailsConnector(BookingService bookingService, OrderAheadService orderAheadService,
                                     GroupRequestService groupRequestService, ConnectorConfigService configService,
                                     CatalogService catalogService, WorkflowService workflowService) {
        this.bookingService = bookingService;
        this.orderAheadService = orderAheadService;
        this.groupRequestService = groupRequestService;
        this.configService = configService;
        this.catalogService = catalogService;
        this.workflowService = workflowService;
    }

    @Override
    public String id() {
        return SiteConstants.DETAILS_CONNECTOR_ID;
    }

    @Override
    public String displayName() {
        return "CAFFEE DELICIOSO — booking & order details";
    }

    @Override
    public ConnectorCategory category() {
        return ConnectorCategory.OTHER;
    }

    @Override
    public boolean enabled() {
        return configService.isEnabled(SiteConstants.DETAILS_CONNECTOR_ID, true);
    }

    @Override
    public Set<ConnectorAction> actions() {
        return Set.of();
    }

    @Override
    public List<QuoteOption> quote(CheckoutContext ctx) {
        Map<String, String> selections = ctx == null ? null : ctx.getSelections();
        String token = selections == null ? null : SiteValidation.trimToNull(selections.get(SiteConstants.DETAILS_CONNECTOR_ID));
        if (token == null) {
            return List.of(); // nothing prepared (or a plain checkout quote) — no option
        }
        if (ctx.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first");
        }
        String workflow = workflowOf(ctx.getItems());
        String label;
        if (token.startsWith(SiteConstants.TOKEN_BOOKING)) {
            requireWorkflow(workflow, SiteConstants.WF_TABLE_BOOKING, "a table booking");
            label = bookingService.consumeForCheckout(token, ctx.getUserId(), ctx.getItems());
        } else if (token.startsWith(SiteConstants.TOKEN_PICKUP)) {
            requireWorkflow(workflow, SiteConstants.WF_ORDER_AHEAD, "an order-ahead order");
            label = orderAheadService.consumeForCheckout(token, ctx.getUserId(), ctx.getItems());
        } else if (token.startsWith(SiteConstants.TOKEN_GROUP)) {
            requireWorkflow(workflow, SiteConstants.WF_GROUP_REQUEST, "a group request");
            label = groupRequestService.consumeForCheckout(token, ctx.getUserId(), ctx.getItems());
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown order details reference");
        }
        return List.of(QuoteOption.builder()
                .connectorId(SiteConstants.DETAILS_CONNECTOR_ID)
                .code(token)
                .label(SiteValidation.truncate(label, 250))
                .amount(BigDecimal.ZERO)
                .detail("Details saved with your order")
                .build());
    }

    private String workflowOf(List<OrderItemSnapshot> items) {
        Set<String> codes = new LinkedHashSet<>();
        for (OrderItemSnapshot i : items == null ? List.<OrderItemSnapshot>of() : items) {
            CatalogItemDto dto = catalogService.resolveOne(i.getItemType(), i.getItemId());
            codes.add(workflowService.resolveWorkflowCode(dto == null ? null : dto.getWorkflowCode()));
        }
        return codes.size() == 1 ? codes.iterator().next() : null;
    }

    private static void requireWorkflow(String actual, String expected, String what) {
        if (!expected.equals(actual)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "These details are for " + what + ", but your cart holds a different kind of order.");
        }
    }
}
