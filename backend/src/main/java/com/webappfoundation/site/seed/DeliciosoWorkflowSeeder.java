package com.webappfoundation.site.seed;

import com.webappfoundation.connector.builtin.EmailConnector;
import com.webappfoundation.connector.demo.DemoRefundConnector;
import com.webappfoundation.dto.WorkflowDto;
import com.webappfoundation.model.RefundPolicy;
import com.webappfoundation.service.WorkflowService;
import com.webappfoundation.site.common.SiteConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Defines CAFFEE DELICIOSO's three workflows via the fenced WorkflowService.defineWorkflow (idempotent; admin
 * edits at /admin/workflow are preserved). Runs after the foundation's default seeding (@Order 0) and before the
 * loyalty auto-binding. ORDER_AHEAD is the order default.
 *
 * <p>Note: the ₹0 workflows (TABLE_BOOKING, GROUP_REQUEST) start in a short SUBMITTED stage so the free-order
 * jump to the onPaidEntry stage is a real transition — that is what fires the "request received" emails.
 */
@Component
public class DeliciosoWorkflowSeeder {

    private static final Logger log = LoggerFactory.getLogger(DeliciosoWorkflowSeeder.class);

    private final WorkflowService workflowService;

    public DeliciosoWorkflowSeeder(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(10)
    public void seed() {
        try {
            workflowService.defineWorkflow(tableBooking());
            workflowService.defineWorkflow(orderAhead());
            workflowService.defineWorkflow(groupRequest());
        } catch (RuntimeException e) {
            log.error("Could not define CAFFEE DELICIOSO workflows: {}", e.getMessage());
        }
    }

    private WorkflowDto tableBooking() {
        return WorkflowDto.builder()
                .code(SiteConstants.WF_TABLE_BOOKING).label("Table & desk booking").staffRole("FLOOR").isDefault(false)
                .stages(List.of(
                        stage("SUBMITTED", "Sending your request", b -> b.initial(true).cancellable(true)
                                .refundPolicy(RefundPolicy.NONE).refundPercent(0).targetMinutes(5)),
                        stage("REQUESTED", "Request received", b -> b.onPaidEntry(true).cancellable(true)
                                .refundPolicy(RefundPolicy.NONE).refundPercent(0).targetMinutes(15)
                                .bindings(bindings(update(), store()))),
                        stage("CONFIRMED", "Your seat is held", b -> b.cancellable(true)
                                .refundPolicy(RefundPolicy.NONE).refundPercent(0).targetMinutes(60)
                                .bindings(bindings(update()))),
                        stage("SEATED", "You're in", b -> b.cancellable(false)
                                .refundPolicy(RefundPolicy.NONE).targetMinutes(240)),
                        stage("COMPLETED", "Thanks for coming", b -> b.terminal(true)
                                .refundPolicy(RefundPolicy.NONE).bindings(bindings(update()))),
                        stage("NO_SHOW", "Missed booking", b -> b.terminal(true).refundPolicy(RefundPolicy.NONE)),
                        stage("CANCELLED", "Cancelled", b -> b.terminal(true).refundPolicy(RefundPolicy.NONE)
                                .bindings(bindings(update(), store())))))
                .build();
    }

    private WorkflowDto orderAhead() {
        return WorkflowDto.builder()
                .code(SiteConstants.WF_ORDER_AHEAD).label("Order ahead").staffRole("KITCHEN").isDefault(true)
                .stages(List.of(
                        stage("PLACED", "Order placed", b -> b.initial(true).cancellable(true)
                                .refundPolicy(RefundPolicy.FULL).refundPercent(100).targetMinutes(5)),
                        stage("PAID", "Confirmed, sent to the bar", b -> b.onPaidEntry(true).cancellable(true)
                                .refundPolicy(RefundPolicy.FULL).refundPercent(100).targetMinutes(5)
                                .bindings(bindings(update(), store()))),
                        stage("PREPARING", "Being made", b -> b.cancellable(false)
                                .refundPolicy(RefundPolicy.NONE).targetMinutes(15)),
                        stage("READY", "Ready at the counter / on its way to your table", b -> b.cancellable(false)
                                .refundPolicy(RefundPolicy.NONE).targetMinutes(20).bindings(bindings(update()))),
                        stage("COMPLETED", "Enjoy", b -> b.terminal(true).refundPolicy(RefundPolicy.NONE)
                                .bindings(bindings(update()))),
                        stage("CANCELLED", "Cancelled", b -> b.terminal(true).refundPolicy(RefundPolicy.NONE)
                                .bindings(bindings(update(), store(),
                                        binding(DemoRefundConnector.ID, DemoRefundConnector.REFUND_ISSUE))))))
                .build();
    }

    private WorkflowDto groupRequest() {
        return WorkflowDto.builder()
                .code(SiteConstants.WF_GROUP_REQUEST).label("Team orders & gatherings").staffRole("MANAGER")
                .isDefault(false)
                .stages(List.of(
                        stage("SUBMITTED", "Sending your request", b -> b.initial(true).cancellable(true)
                                .refundPolicy(RefundPolicy.NONE).refundPercent(0).targetMinutes(5)),
                        stage("RECEIVED", "Request received", b -> b.onPaidEntry(true).cancellable(true)
                                .refundPolicy(RefundPolicy.NONE).refundPercent(0).targetMinutes(120)
                                .bindings(bindings(update(), store()))),
                        stage("QUOTED", "We've sent a plan & price", b -> b.cancellable(true)
                                .refundPolicy(RefundPolicy.NONE).refundPercent(0).targetMinutes(1440)
                                .bindings(bindings(binding(SiteConstants.NOTIFY_CONNECTOR_ID,
                                        SiteConstants.ACTION_EMAIL_QUOTE)))),
                        stage("CONFIRMED", "Locked in", b -> b.cancellable(true)
                                .refundPolicy(RefundPolicy.NONE).refundPercent(0).bindings(bindings(update()))),
                        stage("DELIVERED", "Done, hope it went well", b -> b.terminal(true)
                                .refundPolicy(RefundPolicy.NONE).bindings(bindings(update()))),
                        stage("CANCELLED", "Cancelled", b -> b.terminal(true).refundPolicy(RefundPolicy.NONE)
                                .bindings(bindings(update(), store())))))
                .build();
    }

    private static WorkflowDto.StageDto stage(String code, String label,
                                              Consumer<WorkflowDto.StageDto.StageDtoBuilder> customizer) {
        WorkflowDto.StageDto.StageDtoBuilder b = WorkflowDto.StageDto.builder().code(code).label(label)
                .bindings(new ArrayList<>());
        customizer.accept(b);
        return b.build();
    }

    private static WorkflowDto.BindingDto update() {
        return binding(SiteConstants.NOTIFY_CONNECTOR_ID, SiteConstants.ACTION_EMAIL_UPDATE);
    }

    private static WorkflowDto.BindingDto store() {
        return binding(EmailConnector.ID, EmailConnector.EMAIL_STORE);
    }

    private static WorkflowDto.BindingDto binding(String connectorId, String actionCode) {
        return WorkflowDto.BindingDto.builder().connectorId(connectorId).actionCode(actionCode).enabled(true).build();
    }

    private static List<WorkflowDto.BindingDto> bindings(WorkflowDto.BindingDto... items) {
        return new ArrayList<>(List.of(items));
    }
}
