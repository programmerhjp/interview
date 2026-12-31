package com.followup.clinicalcase;

import com.followup.common.ApiResponse;
import com.followup.iam.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff")
public class StaffController {

    private final WorkbenchService workbenchService;
    private final CaseService caseService;

    public StaffController(WorkbenchService workbenchService, CaseService caseService) {
        this.workbenchService = workbenchService;
        this.caseService = caseService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<CaseDtos.DashboardResponse> dashboard() {
        return ApiResponse.ok(workbenchService.dashboard(CurrentUser.require()));
    }

    @GetMapping("/episodes")
    public ApiResponse<List<CaseDtos.EpisodeListItem>> episodes(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(workbenchService.listEpisodes(CurrentUser.require(), keyword, status));
    }

    @GetMapping("/episodes/{episodeId}")
    public ApiResponse<Map<String, Object>> episodeDetail(@PathVariable Long episodeId) {
        return ApiResponse.ok(workbenchService.episodeDetail(CurrentUser.require(), episodeId));
    }

    @GetMapping("/cases/{caseId}")
    public ApiResponse<Map<String, Object>> caseDetail(@PathVariable Long caseId) {
        return ApiResponse.ok(caseService.detail(CurrentUser.require(), caseId));
    }

    @PostMapping("/cases/{caseId}/handle")
    public ApiResponse<Map<String, Object>> handle(
            @PathVariable Long caseId,
            @Valid @RequestBody CaseDtos.HandleRequest request
    ) {
        return ApiResponse.ok(caseService.handle(CurrentUser.require(), caseId, request));
    }

    @PostMapping("/cases/{caseId}/review-ai")
    public ApiResponse<Map<String, Object>> reviewAi(
            @PathVariable Long caseId,
            @Valid @RequestBody CaseDtos.ReviewAiRequest request
    ) {
        return ApiResponse.ok(caseService.reviewAi(CurrentUser.require(), caseId, request));
    }
}
