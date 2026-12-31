package com.followup.plan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PlanDtos {

    private PlanDtos() {
    }

    public record PlanCreateRequest(
            @NotNull(message = "episodeId 不能为空") Long episodeId,
            @NotBlank(message = "templateCode 不能为空") String templateCode,
            @NotNull(message = "startDate 不能为空") LocalDate startDate
    ) {
    }

    public record TaskBrief(
            Long id,
            String nodeCode,
            String title,
            Instant dueAt,
            String status
    ) {
    }

    public record PlanCreateResponse(
            Long planId,
            Long episodeId,
            String planName,
            LocalDate startDate,
            LocalDate endDate,
            List<TaskBrief> tasks
    ) {
    }
}
