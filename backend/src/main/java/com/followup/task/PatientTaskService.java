package com.followup.task;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.followup.ai.AsyncAiDispatcher;
import com.followup.audit.AuditService;
import com.followup.clinicalcase.FollowupCase;
import com.followup.clinicalcase.FollowupCaseMapper;
import com.followup.clinicalcase.HandlingRecord;
import com.followup.clinicalcase.HandlingRecordMapper;
import com.followup.common.ApiException;
import com.followup.common.TimeZones;
import com.followup.iam.ActorPrincipal;
import com.followup.patient.CareEpisode;
import com.followup.patient.CareEpisodeMapper;
import com.followup.rule.FormValidator;
import com.followup.rule.RuleEvaluation;
import com.followup.rule.RuleEvaluator;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class PatientTaskService {

    private final FollowupTaskMapper taskMapper;
    private final QuestionnaireSubmissionMapper submissionMapper;
    private final PatientObservationMapper observationMapper;
    private final CareEpisodeMapper episodeMapper;
    private final FollowupCaseMapper caseMapper;
    private final HandlingRecordMapper handlingRecordMapper;
    private final FormValidator formValidator;
    private final RuleEvaluator ruleEvaluator;
    private final AsyncAiDispatcher asyncAiDispatcher;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final JdbcTemplate jdbcTemplate;

    public PatientTaskService(
            FollowupTaskMapper taskMapper,
            QuestionnaireSubmissionMapper submissionMapper,
            PatientObservationMapper observationMapper,
            CareEpisodeMapper episodeMapper,
            FollowupCaseMapper caseMapper,
            HandlingRecordMapper handlingRecordMapper,
            FormValidator formValidator,
            RuleEvaluator ruleEvaluator,
            AsyncAiDispatcher asyncAiDispatcher,
            AuditService auditService,
            ObjectMapper objectMapper,
            Clock clock,
            JdbcTemplate jdbcTemplate
    ) {
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.observationMapper = observationMapper;
        this.episodeMapper = episodeMapper;
        this.caseMapper = caseMapper;
        this.handlingRecordMapper = handlingRecordMapper;
        this.formValidator = formValidator;
        this.ruleEvaluator = ruleEvaluator;
        this.asyncAiDispatcher = asyncAiDispatcher;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<TaskDtos.PatientTaskView> today(ActorPrincipal actor) {
        requirePatient(actor);
        // The Day 1 contract includes today and tomorrow (<= tomorrow 23:59:59 +08:00).
        // Use the start of the day after tomorrow as an exclusive upper bound.
        LocalDate today = LocalDate.now(clock.withZone(TimeZones.BUSINESS));
        java.time.Instant dayAfterTomorrowStart = today.plusDays(2)
                .atStartOfDay(TimeZones.BUSINESS)
                .toInstant();
        List<FollowupTask> tasks = taskMapper.selectList(Wrappers.<FollowupTask>lambdaQuery()
                .eq(FollowupTask::getPatientId, actor.getPatientId())
                .in(FollowupTask::getStatus, "PENDING", "OVERDUE")
                .lt(FollowupTask::getDueAt, dayAfterTomorrowStart)
                .orderByAsc(FollowupTask::getDueAt));
        return tasks.stream()
                .sorted(Comparator
                        .comparingInt((FollowupTask task) -> "OVERDUE".equals(task.getStatus()) ? 0 : 1)
                        .thenComparing(FollowupTask::getDueAt))
                .map(this::toPatientTaskView)
                .toList();
    }

    public List<TaskDtos.PatientHistoryItem> history(ActorPrincipal actor) {
        requirePatient(actor);
        List<QuestionnaireSubmission> submissions = submissionMapper.selectList(
                Wrappers.<QuestionnaireSubmission>lambdaQuery()
                        .eq(QuestionnaireSubmission::getPatientId, actor.getPatientId())
                        .orderByDesc(QuestionnaireSubmission::getSubmittedAt)
        );
        Map<Long, FollowupTask> tasks = new LinkedHashMap<>();
        if (!submissions.isEmpty()) {
            List<Long> taskIds = submissions.stream()
                    .map(QuestionnaireSubmission::getTaskId)
                    .distinct()
                    .toList();
            for (FollowupTask task : taskMapper.selectBatchIds(taskIds)) {
                tasks.put(task.getId(), task);
            }
        }
        List<TaskDtos.PatientHistoryItem> items = new ArrayList<>();
        for (QuestionnaireSubmission submission : submissions) {
            FollowupTask task = tasks.get(submission.getTaskId());
            items.add(new TaskDtos.PatientHistoryItem(
                    submission.getId(),
                    submission.getTaskId(),
                    task == null ? null : task.getTitle(),
                    submission.getSubmittedAt(),
                    readJson(submission.getAnswersJsonb()),
                    submission.getFreeText(),
                    submission.getRulePriority(),
                    Boolean.TRUE.equals(submission.getNeedsFollowup()),
                    submission.getAiStatus()
            ));
        }
        return items;
    }

    @Transactional
    public TaskDtos.SubmitResponse submit(
            ActorPrincipal actor,
            Long taskId,
            TaskDtos.SubmitRequest request
    ) {
        requirePatient(actor);
        FollowupTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw ApiException.notFound("随访任务不存在");
        }
        if (!actor.getPatientId().equals(task.getPatientId())) {
            throw ApiException.forbidden("无权提交该任务");
        }
        boolean wasOverdue = "OVERDUE".equals(task.getStatus());

        String idempotencyKey = normalizeKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            acquireIdempotencyLock(idempotencyKey);
            QuestionnaireSubmission existing = submissionMapper.selectOne(
                    Wrappers.<QuestionnaireSubmission>lambdaQuery()
                            .eq(QuestionnaireSubmission::getIdempotencyKey, idempotencyKey)
                            .last("LIMIT 1")
            );
            if (existing != null) {
                if (!actor.getPatientId().equals(existing.getPatientId())) {
                    throw ApiException.conflict("幂等键已被占用");
                }
                if (!taskId.equals(existing.getTaskId())) {
                    throw ApiException.conflict("幂等键已用于其他任务");
                }
                // The task was read before waiting for the advisory lock. Reload it so a
                // concurrent first request that just completed the task is reflected here.
                FollowupTask currentTask = taskMapper.selectById(taskId);
                FollowupCase existingCase = caseMapper.selectOne(
                        Wrappers.<FollowupCase>lambdaQuery()
                                .eq(FollowupCase::getSourceSubmissionId, existing.getId())
                                .orderByDesc(FollowupCase::getId)
                                .last("LIMIT 1")
                );
                return new TaskDtos.SubmitResponse(
                        existing.getId(),
                        taskId,
                        currentTask == null ? task.getStatus() : currentTask.getStatus(),
                        existing.getRulePriority(),
                        Boolean.TRUE.equals(existing.getNeedsFollowup()),
                        existingCase == null ? null : existingCase.getId(),
                        existing.getAiStatus(),
                        true
                );
            }
        }

        if ("COMPLETED".equals(task.getStatus()) || "CANCELLED".equals(task.getStatus())) {
            throw ApiException.conflict("任务已提交或已取消");
        }

        JsonNode answers = request.answers();
        formValidator.validate(readJson(task.getFormSchemaJsonb()), answers);
        RuleEvaluation evaluation = ruleEvaluator.evaluate(answers);
        String freeText = request.freeText() == null ? null : request.freeText().trim();
        String aiStatus = freeText != null && freeText.length() >= 5 ? "PENDING" : "SKIPPED";

        CareEpisode episode = episodeMapper.selectById(task.getEpisodeId());
        if (episode == null) {
            throw ApiException.notFound("就诊周期不存在");
        }
        java.time.Instant now = clock.instant();

        QuestionnaireSubmission submission = new QuestionnaireSubmission();
        submission.setOrgId(task.getOrgId());
        submission.setTaskId(task.getId());
        submission.setEpisodeId(task.getEpisodeId());
        submission.setPatientId(task.getPatientId());
        submission.setAnswersJsonb(answers.toString());
        submission.setFreeText(freeText);
        submission.setRulePriority(evaluation.priority());
        submission.setRuleHitsJsonb(writeJson(evaluation.hits()));
        submission.setNeedsFollowup(evaluation.needsFollowup());
        submission.setAiStatus(aiStatus);
        submission.setIdempotencyKey(idempotencyKey);
        submission.setSubmittedAt(now);
        submissionMapper.insert(submission);

        List<PatientObservation> observations = extractObservations(answers, task, submission.getId(), now);
        for (PatientObservation observation : observations) {
            observationMapper.insert(observation);
        }

        task.setStatus("COMPLETED");
        task.setCompletedAt(now);
        task.setUpdatedAt(now);
        taskMapper.updateById(task);

        FollowupCase newCase = null;
        if (evaluation.needsFollowup()) {
            newCase = new FollowupCase();
            newCase.setOrgId(task.getOrgId());
            newCase.setDeptId(episode.getDeptId());
            newCase.setEpisodeId(task.getEpisodeId());
            newCase.setPatientId(task.getPatientId());
            newCase.setSourceTaskId(task.getId());
            newCase.setSourceSubmissionId(submission.getId());
            newCase.setTriggerSource("RULE");
            newCase.setTitle(truncate("规则红线：" + evaluation.hits().get(0).reason(), 128));
            newCase.setPriority(evaluation.priority());
            newCase.setStatus("OPEN");
            newCase.setAssigneeId(episode.getPrimaryNurseId());
            newCase.setAiReviewStatus("NONE");
            newCase.setOpenedAt(now);
            newCase.setUpdatedAt(now);
            caseMapper.insert(newCase);
        }
        if (wasOverdue) {
            closeOverdueCases(task, episode, submission.getId(), now);
        }

        auditService.log(actor, "TASK_SUBMIT", "TASK", task.getId(), Map.of(
                "submissionId", submission.getId(),
                "rulePriority", evaluation.priority(),
                "needsFollowup", evaluation.needsFollowup(),
                "caseId", newCase == null ? 0L : newCase.getId()
        ));

        if ("PENDING".equals(aiStatus) && TransactionSynchronizationManager.isSynchronizationActive()) {
            Long submissionId = submission.getId();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    asyncAiDispatcher.dispatch(submissionId);
                }
            });
        }

        return new TaskDtos.SubmitResponse(
                submission.getId(),
                task.getId(),
                "COMPLETED",
                evaluation.priority(),
                evaluation.needsFollowup(),
                newCase == null ? null : newCase.getId(),
                aiStatus,
                false
        );
    }

    private List<PatientObservation> extractObservations(
            JsonNode answers,
            FollowupTask task,
            Long submissionId,
            java.time.Instant now
    ) {
        List<PatientObservation> observations = new ArrayList<>();
        addObservation(observations, answers, task, submissionId, "temperature", "TEMP", "℃", now);
        addObservation(observations, answers, task, submissionId, "bpSys", "BP_SYS", "mmHg", now);
        addObservation(observations, answers, task, submissionId, "bpDia", "BP_DIA", "mmHg", now);
        addObservation(observations, answers, task, submissionId, "weight", "WEIGHT", "kg", now);
        addObservation(observations, answers, task, submissionId, "painScore", "PAIN_SCORE", "分", now);
        return observations;
    }

    private void addObservation(
            List<PatientObservation> target,
            JsonNode answers,
            FollowupTask task,
            Long submissionId,
            String answerKey,
            String metricCode,
            String unit,
            java.time.Instant now
    ) {
        JsonNode value = answers == null ? null : answers.get(answerKey);
        if (value == null || !value.isNumber()) {
            return;
        }
        PatientObservation observation = new PatientObservation();
        observation.setOrgId(task.getOrgId());
        observation.setPatientId(task.getPatientId());
        observation.setEpisodeId(task.getEpisodeId());
        observation.setSubmissionId(submissionId);
        observation.setMetricCode(metricCode);
        observation.setValueNum(value.decimalValue());
        observation.setUnit(unit);
        observation.setMeasuredAt(now);
        target.add(observation);
    }

    private TaskDtos.PatientTaskView toPatientTaskView(FollowupTask task) {
        return new TaskDtos.PatientTaskView(
                task.getId(),
                task.getPlanId(),
                task.getEpisodeId(),
                task.getNodeCode(),
                task.getTaskType(),
                task.getTitle(),
                readJson(task.getFormSchemaJsonb()),
                task.getDueAt(),
                task.getStatus(),
                task.getCompletedAt()
        );
    }

    private void requirePatient(ActorPrincipal actor) {
        if (actor == null || !actor.isPatient()) {
            throw ApiException.forbidden("仅患者可访问");
        }
    }

    private void acquireIdempotencyLock(String idempotencyKey) {
        // Use a business prefix so advisory lock hashes cannot collide with other features
        // (for example a future demo_reset lock).
        jdbcTemplate.query(
                "select pg_advisory_xact_lock(hashtextextended(?, 0))",
                ps -> ps.setString(1, "submit_idem:" + idempotencyKey),
                rs -> null
        );
    }

    private void closeOverdueCases(
            FollowupTask task,
            CareEpisode episode,
            Long submissionId,
            java.time.Instant now
    ) {
        List<FollowupCase> overdueCases = caseMapper.selectList(
                Wrappers.<FollowupCase>lambdaQuery()
                        .eq(FollowupCase::getSourceTaskId, task.getId())
                        .eq(FollowupCase::getTriggerSource, "OVERDUE")
                        .ne(FollowupCase::getStatus, "RESOLVED")
        );
        for (FollowupCase followupCase : overdueCases) {
            String previousStatus = followupCase.getStatus();
            followupCase.setStatus("RESOLVED");
            followupCase.setClosedAt(now);
            followupCase.setUpdatedAt(now);
            caseMapper.updateById(followupCase);

            HandlingRecord record = new HandlingRecord();
            record.setOrgId(followupCase.getOrgId());
            record.setCaseId(followupCase.getId());
            record.setAction("CLOSED");
            record.setResultNote("【系统自动关闭】患者已补交完成任务，系统自动关闭逾期提醒");
            record.setCreatedBy(episode.getPrimaryNurseId());
            record.setCreatedAt(now);
            handlingRecordMapper.insert(record);

            auditService.logSystem("OVERDUE_AUTO_CLOSE", "CASE", followupCase.getId(), Map.of(
                    "taskId", task.getId(),
                    "submissionId", submissionId,
                    "previousStatus", previousStatus,
                    "handlingRecordId", record.getId()
            ));
        }
    }

    private String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String normalized = key.trim();
        if (normalized.length() > 64) {
            throw ApiException.badRequest("idempotencyKey 长度不能超过 64");
        }
        return normalized;
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private JsonNode readJson(String value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.readTree(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Invalid JSON stored in database", exception);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to serialize JSON", exception);
        }
    }
}
