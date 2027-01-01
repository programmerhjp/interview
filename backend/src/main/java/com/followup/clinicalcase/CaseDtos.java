package com.followup.clinicalcase;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class CaseDtos {

    private CaseDtos() {
    }

    public record HandleRequest(
            @NotBlank(message = "action 不能为空") String action,
            @NotBlank(message = "resultNote 不能为空") String resultNote,
            Instant nextFollowUpAt
    ) {
    }

    public record ReviewAiRequest(
            @NotBlank(message = "decision 不能为空") String decision,
            String rejectReason
    ) {
    }

    public record CaseQueueItem(
            Long caseId,
            Long episodeId,
            Long patientId,
            String patientName,
            String patientNo,
            String title,
            String priority,
            String triggerSource,
            String status,
            String aiReviewStatus,
            String aiStatus,
            Instant openedAt
    ) {
    }

    public record DashboardResponse(
            long todayDueCount,
            long todayCompletedCount,
            long overdueCount,
            long pendingCaseCount,
            List<CaseQueueItem> priorityQueue
    ) {
    }

    public record EpisodeListItem(
            Long episodeId,
            Long patientId,
            String patientNo,
            String patientName,
            String phoneMasked,
            String deptName,
            String diagnosisTag,
            LocalDate dischargeDate,
            String status,
            Long primaryNurseId,
            long activePlanCount,
            long pendingTaskCount,
            long openCaseCount
    ) {
    }
}
