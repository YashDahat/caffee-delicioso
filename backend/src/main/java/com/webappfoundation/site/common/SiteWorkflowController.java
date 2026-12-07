package com.webappfoundation.site.common;

import com.webappfoundation.exception.ResourceNotFoundException;
import com.webappfoundation.model.Order;
import com.webappfoundation.model.OrderStageEvent;
import com.webappfoundation.model.RefundPolicy;
import com.webappfoundation.model.Workflow;
import com.webappfoundation.model.WorkflowStage;
import com.webappfoundation.repository.OrderRepository;
import com.webappfoundation.repository.OrderStageEventRepository;
import com.webappfoundation.repository.WorkflowRepository;
import com.webappfoundation.security.CurrentUser;
import com.webappfoundation.service.WorkflowService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Public read of the cafe's workflow stages (friendly labels, SLAs, cancel/refund rules) for the customer
 * progress timeline, plus the signed-in owner's stage history for one order.
 */
@RestController
@RequestMapping("/api/v1/site")
public class SiteWorkflowController {

    private static final List<String> SITE_WORKFLOWS = List.of(
            SiteConstants.WF_TABLE_BOOKING, SiteConstants.WF_ORDER_AHEAD, SiteConstants.WF_GROUP_REQUEST);

    private final WorkflowRepository workflowRepository;
    private final WorkflowService workflowService;
    private final OrderRepository orderRepository;
    private final OrderStageEventRepository stageEventRepository;

    public SiteWorkflowController(WorkflowRepository workflowRepository, WorkflowService workflowService,
                                  OrderRepository orderRepository, OrderStageEventRepository stageEventRepository) {
        this.workflowRepository = workflowRepository;
        this.workflowService = workflowService;
        this.orderRepository = orderRepository;
        this.stageEventRepository = stageEventRepository;
    }

    @GetMapping("/workflows")
    public List<WorkflowView> workflows() {
        return SITE_WORKFLOWS.stream()
                .map(code -> workflowRepository.findByCode(code).map(this::view).orElse(null))
                .filter(w -> w != null)
                .toList();
    }

    @GetMapping("/workflows/{code}")
    public WorkflowView workflow(@PathVariable String code) {
        return workflowRepository.findByCode(code).map(this::view)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow not found: " + code));
    }

    @GetMapping("/orders/{orderId}/timeline")
    public List<TimelineEntry> timeline(@CurrentUser Integer userId, @PathVariable Long orderId) {
        SiteValidation.requireUser(userId);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!userId.equals(order.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your order");
        }
        Map<String, WorkflowStage> stages = workflowService.stages(order.getWorkflowCode()).stream()
                .collect(Collectors.toMap(WorkflowStage::getCode, Function.identity(), (a, b) -> a));
        return stageEventRepository.findByOrderIdOrderByEnteredAtAsc(orderId).stream()
                .filter(e -> !e.isMigration())
                .map(e -> toEntry(e, stages.get(e.getStageCode())))
                .toList();
    }

    private TimelineEntry toEntry(OrderStageEvent e, WorkflowStage s) {
        return new TimelineEntry(e.getStageCode(), s == null ? e.getStageCode() : s.getLabel(), e.getEnteredAt());
    }

    private WorkflowView view(Workflow w) {
        List<StageView> stages = workflowService.stages(w.getCode()).stream()
                .map(s -> new StageView(s.getCode(), s.getLabel(), s.getOrdinal(), s.isInitial(), s.isOnPaidEntry(),
                        s.isTerminal(), s.isCancellable(), s.getRefundPolicy(), s.getRefundPercent(),
                        s.getTargetMinutes()))
                .toList();
        return new WorkflowView(w.getCode(), w.getLabel(), w.getStaffRole(), stages);
    }

    public record WorkflowView(String code, String label, String staffRole, List<StageView> stages) {
    }

    public record StageView(String code, String label, int ordinal, boolean initial, boolean onPaidEntry,
                            boolean terminal, boolean cancellable, RefundPolicy refundPolicy, Integer refundPercent,
                            Integer targetMinutes) {
    }

    public record TimelineEntry(String stageCode, String stageLabel, Instant enteredAt) {
    }
}
