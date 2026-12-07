package com.webappfoundation.site.group;

import com.webappfoundation.dto.BulkUploadResult;
import com.webappfoundation.model.Order;
import com.webappfoundation.repository.OrderRepository;
import com.webappfoundation.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Admin: group request types, the requests list, and quotes (optionally moving the order to QUOTED). */
@RestController
@RequestMapping("/api/v1/admin/site")
public class SiteAdminGroupController {

    private final GroupRequestService service;
    private final OrderService orderService;
    private final OrderRepository orderRepository;

    public SiteAdminGroupController(GroupRequestService service, OrderService orderService,
                                    OrderRepository orderRepository) {
        this.service = service;
        this.orderService = orderService;
        this.orderRepository = orderRepository;
    }

    @GetMapping("/group-packages")
    public List<GroupRequestService.PackageView> packages() {
        return service.adminPackages();
    }

    @PostMapping("/group-packages")
    public GroupRequestService.PackageView create(@RequestBody GroupRequestService.PackageRequest req) {
        return service.createPackage(req);
    }

    @PutMapping("/group-packages/{id}")
    public GroupRequestService.PackageView update(@PathVariable Long id,
                                                  @RequestBody GroupRequestService.PackageRequest req) {
        return service.updatePackage(id, req);
    }

    @DeleteMapping("/group-packages/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deletePackage(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/group-packages/bulk-upload")
    public BulkUploadResult bulkPackages(@RequestParam("file") MultipartFile file) {
        return service.bulkImportPackages(file);
    }

    @GetMapping("/group-requests")
    public List<GroupRequestService.AdminGroupView> requests() {
        return service.adminList();
    }

    @PutMapping("/group-requests/{orderId}/quote")
    public GroupRequestService.AdminGroupView quote(@PathVariable Long orderId,
                                                    @RequestBody GroupRequestService.QuoteRequest req) {
        GroupRequestService.GroupView view = service.updateQuote(orderId, req.getQuoteNote(), req.getQuoteAmount());
        Order order = orderRepository.findById(orderId).orElse(null);
        if (Boolean.TRUE.equals(req.getMoveToQuoted()) && order != null
                && "RECEIVED".equals(order.getCurrentStageCode())) {
            orderService.advanceStage(orderId, "QUOTED");
            order = orderRepository.findById(orderId).orElse(order);
        }
        return new GroupRequestService.AdminGroupView(orderId, order == null ? null : order.getOrderNumber(),
                order == null ? null : order.getCurrentStageCode(), view);
    }

    @PostMapping("/group-requests/bulk-upload")
    public BulkUploadResult bulkQuotes(@RequestParam("file") MultipartFile file) {
        return service.bulkImportQuotes(file);
    }
}
