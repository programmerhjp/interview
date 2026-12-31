package com.followup.task;

import com.followup.common.ApiResponse;
import com.followup.iam.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/patient")
public class PatientController {

    private final PatientTaskService patientTaskService;

    public PatientController(PatientTaskService patientTaskService) {
        this.patientTaskService = patientTaskService;
    }

    @GetMapping("/today")
    public ApiResponse<List<TaskDtos.PatientTaskView>> today() {
        return ApiResponse.ok(patientTaskService.today(CurrentUser.require()));
    }

    @GetMapping("/history")
    public ApiResponse<List<TaskDtos.PatientHistoryItem>> history() {
        return ApiResponse.ok(patientTaskService.history(CurrentUser.require()));
    }

    @PostMapping("/tasks/{taskId}/submit")
    public ApiResponse<TaskDtos.SubmitResponse> submit(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskDtos.SubmitRequest request
    ) {
        return ApiResponse.ok(patientTaskService.submit(CurrentUser.require(), taskId, request));
    }
}
