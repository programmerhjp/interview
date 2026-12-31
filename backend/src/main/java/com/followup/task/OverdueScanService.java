package com.followup.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.followup.patient.CareEpisode;
import com.followup.patient.CareEpisodeMapper;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OverdueScanService {

    private static final Logger log = LoggerFactory.getLogger(OverdueScanService.class);

    private final FollowupTaskMapper taskMapper;
    private final CareEpisodeMapper episodeMapper;
    private final OverdueTransitionService overdueTransitionService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public OverdueScanService(
            FollowupTaskMapper taskMapper,
            CareEpisodeMapper episodeMapper,
            OverdueTransitionService overdueTransitionService,
            PlatformTransactionManager transactionManager,
            Clock clock
    ) {
        this.taskMapper = taskMapper;
        this.episodeMapper = episodeMapper;
        this.overdueTransitionService = overdueTransitionService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.overdue-scan-ms:300000}")
    public void scanOverdue() {
        java.time.Instant now = clock.instant();
        List<FollowupTask> pending = taskMapper.selectList(Wrappers.<FollowupTask>lambdaQuery()
                .eq(FollowupTask::getStatus, "PENDING")
                .lt(FollowupTask::getDueAt, now)
                .orderByAsc(FollowupTask::getDueAt)
                .last("LIMIT 200"));
        if (pending.isEmpty()) {
            return;
        }
        Set<Long> episodeIds = pending.stream()
                .map(FollowupTask::getEpisodeId)
                .collect(Collectors.toSet());
        Map<Long, CareEpisode> episodes = episodeMapper.selectBatchIds(episodeIds).stream()
                .collect(Collectors.toMap(CareEpisode::getId, Function.identity()));
        for (FollowupTask task : pending) {
            CareEpisode episode = episodes.get(task.getEpisodeId());
            if (episode == null) {
                log.warn("Skip overdue task {} because episode {} is missing",
                        task.getId(), task.getEpisodeId());
                continue;
            }
            try {
                transactionTemplate.executeWithoutResult(status -> {
                    // Re-read inside the per-task transaction so a stale scan snapshot cannot
                    // overwrite a concurrent patient submission or duplicate another scan.
                    FollowupTask current = taskMapper.selectById(task.getId());
                    if (current == null
                            || !"PENDING".equals(current.getStatus())
                            || !current.getDueAt().isBefore(now)) {
                        return;
                    }
                    overdueTransitionService.markOverdue(current, episode, now);
                });
            } catch (DataIntegrityViolationException exception) {
                log.warn("Skip overdue task {} after data conflict: {}",
                        task.getId(), exception.getMessage());
            } catch (RuntimeException exception) {
                log.warn("Overdue task {} failed and will be retried next scan: {}",
                        task.getId(), exception.getMessage());
            }
        }
    }
}
