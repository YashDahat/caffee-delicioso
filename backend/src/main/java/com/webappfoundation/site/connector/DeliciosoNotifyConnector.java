package com.webappfoundation.site.connector;

import com.webappfoundation.connector.ActionConnector;
import com.webappfoundation.connector.ConnectorAction;
import com.webappfoundation.connector.ConnectorCategory;
import com.webappfoundation.connector.ConnectorResult;
import com.webappfoundation.connector.OrderStageContext;
import com.webappfoundation.model.Order;
import com.webappfoundation.model.User;
import com.webappfoundation.model.WorkflowStage;
import com.webappfoundation.repository.OrderRepository;
import com.webappfoundation.repository.UserRepository;
import com.webappfoundation.service.ConnectorConfigService;
import com.webappfoundation.service.EmailService;
import com.webappfoundation.service.WorkflowService;
import com.webappfoundation.site.booking.BookingService;
import com.webappfoundation.site.common.SiteConstants;
import com.webappfoundation.site.group.GroupRequestDetails;
import com.webappfoundation.site.group.GroupRequestService;
import com.webappfoundation.site.orderahead.OrderAheadService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * The cafe's customer emails as a connector (bound per stage in the workflow seeder, editable at /admin/workflow):
 * {@code delicioso.email.update} = friendly stage label + the booking/pickup/request summary (+ a feedback
 * invitation on the success stage); {@code delicioso.email.quote} = the manager's quote note and amount.
 */
@Component
public class DeliciosoNotifyConnector implements ActionConnector {

    private final EmailService emailService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final WorkflowService workflowService;
    private final BookingService bookingService;
    private final OrderAheadService orderAheadService;
    private final GroupRequestService groupRequestService;
    private final ConnectorConfigService configService;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    public DeliciosoNotifyConnector(EmailService emailService, UserRepository userRepository,
                                    OrderRepository orderRepository, WorkflowService workflowService,
                                    BookingService bookingService, OrderAheadService orderAheadService,
                                    GroupRequestService groupRequestService, ConnectorConfigService configService) {
        this.emailService = emailService;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.workflowService = workflowService;
        this.bookingService = bookingService;
        this.orderAheadService = orderAheadService;
        this.groupRequestService = groupRequestService;
        this.configService = configService;
    }

    @Override
    public String id() {
        return SiteConstants.NOTIFY_CONNECTOR_ID;
    }

    @Override
    public String displayName() {
        return "CAFFEE DELICIOSO — customer emails";
    }

    @Override
    public ConnectorCategory category() {
        return ConnectorCategory.NOTIFICATION;
    }

    @Override
    public boolean enabled() {
        return configService.isEnabled(SiteConstants.NOTIFY_CONNECTOR_ID, true);
    }

    @Override
    public Set<ConnectorAction> actions() {
        return Set.of(
                new ConnectorAction(SiteConstants.ACTION_EMAIL_UPDATE, "Email customer a friendly update"),
                new ConnectorAction(SiteConstants.ACTION_EMAIL_QUOTE, "Email customer the group quote"));
    }

    @Override
    public ConnectorResult execute(String actionCode, OrderStageContext ctx) {
        if (ctx == null || ctx.getOrderId() == null) {
            return ConnectorResult.fail("No order in context");
        }
        Order order = orderRepository.findById(ctx.getOrderId()).orElse(null);
        if (order == null) {
            return ConnectorResult.fail("Order not found");
        }
        User user = ctx.getUserId() == null ? null : userRepository.findById(ctx.getUserId()).orElse(null);
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ConnectorResult.fail("No customer email");
        }
        String stageLabel = stageLabel(order.getWorkflowCode(), ctx.getStageCode());
        String link = baseUrl + "/orders/" + order.getId();
        String greeting = "Hi " + esc(user.getFirstName() == null ? "there" : user.getFirstName()) + ",";
        String subject;
        StringBuilder body = new StringBuilder();
        if (SiteConstants.ACTION_EMAIL_QUOTE.equals(actionCode)) {
            GroupRequestDetails d = groupRequestService.forOrder(order).orElse(null);
            if (d == null || d.getQuoteNote() == null) {
                return ConnectorResult.fail("No quote recorded for this request yet");
            }
            subject = "CAFFEE DELICIOSO · Your plan & price · " + order.getOrderNumber();
            body.append("<p>").append(greeting).append("</p>")
                    .append("<p>Here's our plan for <strong>").append(esc(groupRequestService.summary(d)))
                    .append("</strong>:</p>")
                    .append("<p style='white-space:pre-line'>").append(esc(d.getQuoteNote())).append("</p>");
            if (d.getQuoteAmount() != null) {
                body.append("<p><strong>Quoted total: ₹").append(d.getQuoteAmount().toPlainString())
                        .append("</strong> (payable at the cafe).</p>");
            }
            body.append("<p>Reply on WhatsApp (+91 75076 57070) or call us to lock it in.</p>");
        } else if (SiteConstants.ACTION_EMAIL_UPDATE.equals(actionCode)) {
            subject = "CAFFEE DELICIOSO · " + stageLabel + " · " + order.getOrderNumber();
            body.append("<p>").append(greeting).append("</p>")
                    .append("<p>Update on <strong>").append(esc(order.getOrderNumber())).append("</strong>: <strong>")
                    .append(esc(stageLabel)).append("</strong>.</p>");
            String summary = detailsSummary(order);
            if (summary != null) {
                body.append("<p>").append(esc(summary)).append("</p>");
            }
            if (SiteConstants.SUCCESS_STAGES.contains(ctx.getStageCode())) {
                body.append("<p>How did it go? Leave quick feedback on your order page — it earns you reward coins.</p>");
            }
        } else {
            return ConnectorResult.fail("Unknown action " + actionCode);
        }
        body.append("<p><a href='").append(link).append("' style='background:#5b3a29;color:#fff;padding:10px 18px;")
                .append("border-radius:6px;text-decoration:none'>View details</a></p>")
                .append("<p style='color:#888;font-size:12px'>CAFFEE DELICIOSO, Baner, Pune · +91 75076 57070. ")
                .append("Need help? Open Support from your account.</p>");
        String html = "<div style='font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#212121'>"
                + body + "</div>";
        boolean sent = emailService.sendHtml(user.getEmail(), subject, html);
        return sent ? ConnectorResult.ok("Emailed customer") : ConnectorResult.fail("Email send failed");
    }

    private String detailsSummary(Order order) {
        String wf = order.getWorkflowCode();
        if (SiteConstants.WF_TABLE_BOOKING.equals(wf)) {
            return bookingService.forOrder(order).map(bookingService::summary).orElse(null);
        }
        if (SiteConstants.WF_ORDER_AHEAD.equals(wf)) {
            return orderAheadService.forOrder(order).map(orderAheadService::summary).orElse(null);
        }
        if (SiteConstants.WF_GROUP_REQUEST.equals(wf)) {
            return groupRequestService.forOrder(order).map(groupRequestService::summary).orElse(null);
        }
        return null;
    }

    private String stageLabel(String workflowCode, String stageCode) {
        try {
            WorkflowStage s = workflowService.stage(workflowCode, stageCode);
            return s.getLabel() == null ? stageCode : s.getLabel();
        } catch (RuntimeException e) {
            return stageCode;
        }
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
