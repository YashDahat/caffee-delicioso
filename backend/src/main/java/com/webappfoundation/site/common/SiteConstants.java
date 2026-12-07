package com.webappfoundation.site.common;

import java.util.Set;

/** Shared codes for CAFFEE DELICIOSO's workflows, sellable types and connectors. */
public final class SiteConstants {

    private SiteConstants() {
    }

    public static final String WF_TABLE_BOOKING = "TABLE_BOOKING";
    public static final String WF_ORDER_AHEAD = "ORDER_AHEAD";
    public static final String WF_GROUP_REQUEST = "GROUP_REQUEST";

    public static final String ITEM_SEATING = "SEATING";
    public static final String ITEM_GROUP_PACKAGE = "GROUP_PACKAGE";
    public static final String ITEM_PRODUCT = "PRODUCT";

    /** QuoteConnector that carries a prepared details token through checkout (connectorSelections key). */
    public static final String DETAILS_CONNECTOR_ID = "delicioso.details";
    /** ActionConnector that sends the cafe's own customer emails. */
    public static final String NOTIFY_CONNECTOR_ID = "delicioso.notify";
    public static final String ACTION_EMAIL_UPDATE = "delicioso.email.update";
    public static final String ACTION_EMAIL_QUOTE = "delicioso.email.quote";

    public static final String TOKEN_BOOKING = "BK-";
    public static final String TOKEN_PICKUP = "OA-";
    public static final String TOKEN_GROUP = "GR-";

    /** Booking stages that no longer hold a seat. */
    public static final Set<String> NOT_HOLDING_STAGES = Set.of("CANCELLED", "NO_SHOW", "COMPLETED");
    /** Terminal success stages across the three workflows (visits / stamps / feedback prompts). */
    public static final Set<String> SUCCESS_STAGES = Set.of("COMPLETED", "DELIVERED");
}
