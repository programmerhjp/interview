package com.followup.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.followup.audit.AuditService;
import com.followup.clinicalcase.FollowupCase;
import com.followup.clinicalcase.FollowupCaseMapper;
import com.followup.patient.CareEpisode;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class OverdueTransitionService {

    private final FollowupTaskMapper taskMapper;
    private final FollowupCaseMapper caseMapper;
    private final AuditService auditService;

    public OverdueTransitionService(
            FollowupTaskMapper taskMapper,
            FollowupCaseMapper caseMapper,
            AuditService auditService
    ) {
        this.taskMapper = taskMapper;
        this.caseMapper = caseMapper;
        this.auditService = auditService;
    }

    /**
     * Marks a past-due task as OVERDUE and creates its OVERDUE case once.
     * Callers own the transaction boundary so that one failure does not roll back other tasks.
     */
    public FollowupCase markOverdue(FollowupTask task, CareEpisode episode, Instant now) {
        if (task == null || episode == null) {
            return null;
        }
        if ("COMPLETED".equals(task.getStatus()) || "CANCELLED".equals(task.getStatus())) {
            return null;
        }
        if (!"OVERDUE".equals(task.getStatus())) {
            task.setStatus("OVERDUE");
            task.setUpdatedAt(now);
            taskMapper.updateById(task);
        }

        FollowupCase existing = caseMapper.selectOne(Wrappers.<FollowupCase>lambdaQuery()
                .eq(FollowupCase::getSourceTaskId, task.getId())
                .eq(FollowupCase::getTriggerSource, "OVERDUE")
                .ne(FollowupCase::getStatus, "RESOLVED")
                .last("LIMIT 1"));
        if (existing != null) {
            return existing;
        }

        FollowupCase followupCase = new FollowupCase();
        followupCase.setOrgId(task.getOrgId());
        followupCase.setDeptId(episode.getDeptId());
        followupCase.setEpisodeId(task.getEpisodeId());
        followupCase.setPatientId(task.getPatientId());
        followupCase.setSourceTaskId(task.getId());
        followupCase.setTriggerSource("OVERDUE");
        followupCase.setTitle(truncate("任务逾期未完成：" + task.getTitle(), 128));
        followupCase.setPriority("MEDIUM");
        followupCase.setStatus("OPEN");
        followupCase.setAssigneeId(episode.getPrimaryNurseId());
        followupCase.setAiReviewStatus("NONE");
        followupCase.setOpenedAt(now);
        followupCase.setUpdatedAt(now);
        caseMapper.insert(followupCase);
        auditService.logSystem("TASK_OVERDUE", "TASK", task.getId(), Map.of(
                "caseId", followupCase.getId()
        ));
        return followupCase;
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
