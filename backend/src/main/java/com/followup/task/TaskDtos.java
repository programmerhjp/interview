package com.followup.task;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class TaskDtos {

    private TaskDtos() {
    }

    public record SubmitRequest(
            String idempotencyKey,
            @NotNull(message = "answers 不能为空") JsonNode answers,
            @Size(max = 2000, message = "留言内容不能超过 2000 字")
            String freeText
    ) {
    }

    public record SubmitResponse(
            Long submissionId,
            Long taskId,
            String taskStatus,
            String rulePriority,
            boolean needsFollowup,
            Long caseId,
            String aiStatus,
            boolean replayed
    ) {
    }

    public record PatientTaskView(
            Long id,
            Long planId,
            Long episodeId,
            String nodeCode,
            String taskType,
            String title,
            JsonNode formSchema,
            Instant dueAt,
            String status,
            Instant completedAt
    ) {
    }

    public record PatientHistoryItem(
            Long submissionId,
            Long taskId,
            String taskTitle,
            String taskType,
            JsonNode formSchema,
            Instant submittedAt,
            JsonNode answers,
            String freeText,
            String rulePriority,
            boolean needsFollowup,
            String aiStatus
    ) {
    }
}
