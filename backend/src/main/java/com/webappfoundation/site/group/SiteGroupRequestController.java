package com.webappfoundation.site.group;

import com.webappfoundation.security.CurrentUser;
import com.webappfoundation.site.common.SiteValidation;
import com.webappfoundation.site.common.SiteValidationResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Team orders & gatherings: public request types, signed-in validate/prepare. */
@RestController
@RequestMapping("/api/v1/site")
public class SiteGroupRequestController {

    private final GroupRequestService service;

    public SiteGroupRequestController(GroupRequestService service) {
        this.service = service;
    }

    @GetMapping("/group-packages")
    public List<GroupRequestService.PackageView> packages() {
        return service.publicPackages();
    }

    @PostMapping("/group-requests/validate")
    public SiteValidationResult validate(@CurrentUser Integer userId, @RequestBody GroupRequestService.GroupRequest req) {
        SiteValidation.requireUser(userId);
        return service.validate(req);
    }

    @PostMapping("/group-requests/prepare")
    public GroupRequestService.PreparedGroup prepare(@CurrentUser Integer userId,
                                                     @RequestBody GroupRequestService.GroupRequest req) {
        return service.prepare(userId, req);
    }
}
