package com.g1.msidentiteins.web;

import com.g1.msidentiteins.entity.IdentityMergeLog;
import com.g1.msidentiteins.security.ActorContext;
import com.g1.msidentiteins.service.IdentityLifecycleService;
import com.g1.msidentiteins.web.dto.MergeRequest;
import com.g1.msidentiteins.web.dto.MergeResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Identity lifecycle endpoints (merge / split) owned by LOT 3.
 */
@RestController
@RequestMapping("/api/v1/ins")
public class IdentityLifecycleController {

    private final IdentityLifecycleService identityLifecycleService;

    public IdentityLifecycleController(IdentityLifecycleService identityLifecycleService) {
        this.identityLifecycleService = identityLifecycleService;
    }

    @PostMapping("/merge")
    public MergeResponse mergeOrSplit(
            @Valid @RequestBody MergeRequest request,
            @AuthenticationPrincipal ActorContext actor) {
        return identityLifecycleService.mergeOrSplit(request, actor);
    }

    @GetMapping("/merge/history")
    public List<IdentityMergeLog> history(@RequestParam(required = false) String ins) {
        return identityLifecycleService.getHistory(ins);
    }
}
