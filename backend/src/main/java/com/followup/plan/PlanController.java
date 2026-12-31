package com.followup.plan;

import com.followup.common.ApiResponse;
import com.followup.iam.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff/plans")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    @PostMapping
    public ApiResponse<PlanDtos.PlanCreateResponse> createPlan(
            @Valid @RequestBody PlanDtos.PlanCreateRequest request
    ) {
        return ApiResponse.ok(planService.createPlan(CurrentUser.require(), request));
    }
}
