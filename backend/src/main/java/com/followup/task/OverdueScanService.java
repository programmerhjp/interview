package com.followup.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.followup.audit.AuditService;
import com.followup.clinicalcase.FollowupCase;
import com.followup.clinicalcase.FollowupCaseMapper;
import com.followup.patient.CareEpisode;
import com.followup.patient.CareEpisodeMapper;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OverdueScanService {

    private final FollowupTaskMapper taskMapper;
    private final FollowupCaseMapper caseMapper;
    private final CareEpisodeMapper episodeMapper;
    private final AuditService auditService;
    private final Clock clock;

    public OverdueScanService(
            FollowupTaskMapper taskMapper,
            FollowupCaseMapper caseMapper,
            CareEpisodeMapper episodeMapper,
            AuditService auditService,
            Clock clock
    ) {
        this.taskMapper = taskMapper;
        this.caseMapper = caseMapper;
        this.episodeMapper = episodeMapper;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.overdue-scan-ms:300000}")
    @Transactional
    public void scanOverdue() {
        java.time.Instant now = clock.instant();
        List<FollowupTask> pending = taskMapper.selectList(Wrappers.<FollowupTask>lambdaQuery()
                .eq(FollowupTask::getStatus, "PENDING")
                .lt(FollowupTask::getDueAt, now)
                .orderByAsc(FollowupTask::getDueAt)
                .last("LIMIT 200"));
        for (FollowupTask task : pending) {
            task.setStatus("OVERDUE");
            task.setUpdatedAt(now);
            taskMapper.updateById(task);

            Long existing = caseMapper.selectCount(Wrappers.<FollowupCase>lambdaQuery()
                    .eq(FollowupCase::getSourceTaskId, task.getId())
                    .eq(FollowupCase::getTriggerSource, "OVERDUE")
                    .ne(FollowupCase::getStatus, "RESOLVED"));
            if (existing != null && existing > 0) {
                continue;
            }
            CareEpisode episode = episodeMapper.selectById(task.getEpisodeId());
            if (episode == null) {
                continue;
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
        }
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
