package com.followup.clinicalcase;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.followup.common.ApiException;
import com.followup.common.TimeZones;
import com.followup.iam.ActorPrincipal;
import com.followup.patient.AccessService;
import com.followup.patient.CareEpisode;
import com.followup.patient.CareEpisodeMapper;
import com.followup.patient.Patient;
import com.followup.patient.PatientMapper;
import com.followup.plan.FollowupPlan;
import com.followup.plan.FollowupPlanMapper;
import com.followup.task.FollowupTask;
import com.followup.task.FollowupTaskMapper;
import com.followup.task.PatientObservation;
import com.followup.task.PatientObservationMapper;
import com.followup.task.QuestionnaireSubmission;
import com.followup.task.QuestionnaireSubmissionMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class WorkbenchService {

    private final AccessService accessService;
    private final CareEpisodeMapper episodeMapper;
    private final FollowupTaskMapper taskMapper;
    private final FollowupCaseMapper caseMapper;
    private final PatientMapper patientMapper;
    private final FollowupPlanMapper planMapper;
    private final QuestionnaireSubmissionMapper submissionMapper;
    private final PatientObservationMapper observationMapper;
    private final HandlingRecordMapper handlingRecordMapper;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public WorkbenchService(
            AccessService accessService,
            CareEpisodeMapper episodeMapper,
            FollowupTaskMapper taskMapper,
            FollowupCaseMapper caseMapper,
            PatientMapper patientMapper,
            FollowupPlanMapper planMapper,
            QuestionnaireSubmissionMapper submissionMapper,
            PatientObservationMapper observationMapper,
            HandlingRecordMapper handlingRecordMapper,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.accessService = accessService;
        this.episodeMapper = episodeMapper;
        this.taskMapper = taskMapper;
        this.caseMapper = caseMapper;
        this.patientMapper = patientMapper;
        this.planMapper = planMapper;
        this.submissionMapper = submissionMapper;
        this.observationMapper = observationMapper;
        this.handlingRecordMapper = handlingRecordMapper;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public CaseDtos.DashboardResponse dashboard(ActorPrincipal actor) {
        if (!actor.isStaff()) {
            throw ApiException.forbidden("仅医护人员可访问");
        }
        List<CareEpisode> accessibleEpisodes = accessService.accessibleEpisodes(actor);
        Set<Long> episodeIds = accessibleEpisodes.stream().map(CareEpisode::getId).collect(Collectors.toSet());

        List<FollowupTask> tasks = episodeIds.isEmpty()
                ? List.of()
                : taskMapper.selectList(Wrappers.<FollowupTask>lambdaQuery()
                .in(FollowupTask::getEpisodeId, episodeIds));
        List<FollowupCase> accessibleCases = accessibleCases(actor, episodeIds);
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock.withZone(TimeZones.BUSINESS));
        Instant todayStart = today.atStartOfDay(TimeZones.BUSINESS).toInstant();
        Instant tomorrowStart = today.plusDays(1).atStartOfDay(TimeZones.BUSINESS).toInstant();

        long todayDueCount = tasks.stream()
                .filter(task -> !"CANCELLED".equals(task.getStatus()))
                .filter(task -> !task.getDueAt().isBefore(todayStart) && task.getDueAt().isBefore(tomorrowStart))
                .count();
        long todayCompletedCount = tasks.stream()
                .filter(task -> !task.getDueAt().isBefore(todayStart) && task.getDueAt().isBefore(tomorrowStart))
                .filter(task -> "COMPLETED".equals(task.getStatus()))
                .count();
        long overdueCount = tasks.stream()
                .filter(task -> "OVERDUE".equals(task.getStatus())
                        || ("PENDING".equals(task.getStatus()) && task.getDueAt().isBefore(now)))
                .count();
        long pendingCaseCount = accessibleCases.stream()
                .filter(followupCase -> "OPEN".equals(followupCase.getStatus())
                        || "IN_PROGRESS".equals(followupCase.getStatus()))
                .count();

        List<FollowupCase> openCases = accessibleCases.stream()
                .filter(followupCase -> "OPEN".equals(followupCase.getStatus())
                        || "IN_PROGRESS".equals(followupCase.getStatus()))
                .sorted(Comparator
                        .comparingInt((FollowupCase value) -> priorityRank(value.getPriority())).reversed()
                        .thenComparingInt(value -> triggerRank(value.getTriggerSource()))
                        .thenComparing(FollowupCase::getOpenedAt))
                .limit(50)
                .toList();
        Map<Long, Patient> patientMap = patientsById(openCases.stream()
                .map(FollowupCase::getPatientId)
                .collect(Collectors.toSet()));
        Map<Long, QuestionnaireSubmission> submissionMap = submissionsByIds(openCases.stream()
                .map(FollowupCase::getSourceSubmissionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        List<CaseDtos.CaseQueueItem> queue = openCases.stream()
                .map(value -> {
                    Patient patient = patientMap.get(value.getPatientId());
                    QuestionnaireSubmission submission = value.getSourceSubmissionId() == null
                            ? null : submissionMap.get(value.getSourceSubmissionId());
                    return new CaseDtos.CaseQueueItem(
                            value.getId(),
                            value.getEpisodeId(),
                            value.getPatientId(),
                            patient == null ? null : patient.getName(),
                            patient == null ? null : patient.getPatientNo(),
                            value.getTitle(),
                            value.getPriority(),
                            value.getTriggerSource(),
                            value.getStatus(),
                            value.getAiReviewStatus(),
                            submission == null ? null : submission.getAiStatus(),
                            value.getOpenedAt()
                    );
                })
                .toList();
        return new CaseDtos.DashboardResponse(
                todayDueCount,
                todayCompletedCount,
                overdueCount,
                pendingCaseCount,
                queue
        );
    }

    public List<CaseDtos.EpisodeListItem> listEpisodes(ActorPrincipal actor, String keyword, String status) {
        List<CareEpisode> episodes = accessService.accessibleEpisodes(actor);
        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase();
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();
        Map<Long, Patient> patients = patientsById(episodes.stream()
                .map(CareEpisode::getPatientId)
                .collect(Collectors.toSet()));
        List<CaseDtos.EpisodeListItem> result = new ArrayList<>();
        for (CareEpisode episode : episodes) {
            if (!normalizedStatus.isBlank() && !normalizedStatus.equals(episode.getStatus())) {
                continue;
            }
            Patient patient = patients.get(episode.getPatientId());
            if (patient == null) {
                continue;
            }
            if (!normalizedKeyword.isBlank()) {
                String text = (patient.getName() + " " + patient.getPatientNo() + " "
                        + patient.getPhoneMasked()).toLowerCase();
                if (!text.contains(normalizedKeyword)) {
                    continue;
                }
            }
            long activePlanCount = planMapper.selectCount(Wrappers.<FollowupPlan>lambdaQuery()
                    .eq(FollowupPlan::getEpisodeId, episode.getId())
                    .eq(FollowupPlan::getStatus, "ACTIVE"));
            long pendingTaskCount = taskMapper.selectCount(Wrappers.<FollowupTask>lambdaQuery()
                    .eq(FollowupTask::getEpisodeId, episode.getId())
                    .in(FollowupTask::getStatus, "PENDING", "OVERDUE"));
            long openCaseCount = caseMapper.selectCount(Wrappers.<FollowupCase>lambdaQuery()
                    .eq(FollowupCase::getEpisodeId, episode.getId())
                    .in(FollowupCase::getStatus, "OPEN", "IN_PROGRESS"));
            result.add(new CaseDtos.EpisodeListItem(
                    episode.getId(),
                    patient.getId(),
                    patient.getPatientNo(),
                    patient.getName(),
                    patient.getPhoneMasked(),
                    episode.getDeptName(),
                    episode.getDiagnosisTag(),
                    episode.getDischargeDate(),
                    episode.getStatus(),
                    episode.getPrimaryNurseId(),
                    activePlanCount,
                    pendingTaskCount,
                    openCaseCount
            ));
        }
        return result;
    }

    public Map<String, Object> episodeDetail(ActorPrincipal actor, Long episodeId) {
        CareEpisode episode = accessService.requireEpisodeAccess(actor, episodeId);
        Patient patient = patientMapper.selectById(episode.getPatientId());
        if (patient == null) {
            throw ApiException.notFound("患者不存在");
        }
        List<FollowupPlan> plans = planMapper.selectList(Wrappers.<FollowupPlan>lambdaQuery()
                .eq(FollowupPlan::getEpisodeId, episodeId)
                .orderByDesc(FollowupPlan::getId));
        List<FollowupTask> tasks = taskMapper.selectList(Wrappers.<FollowupTask>lambdaQuery()
                .eq(FollowupTask::getEpisodeId, episodeId)
                .orderByAsc(FollowupTask::getDueAt));
        Map<Long, QuestionnaireSubmission> submissions = submissionsByTask(tasks);
        List<PatientObservation> observations = observationMapper.selectList(
                Wrappers.<PatientObservation>lambdaQuery()
                        .eq(PatientObservation::getEpisodeId, episodeId)
                        .orderByDesc(PatientObservation::getMeasuredAt));
        List<FollowupCase> cases = caseMapper.selectList(Wrappers.<FollowupCase>lambdaQuery()
                .eq(FollowupCase::getEpisodeId, episodeId)
                .orderByDesc(FollowupCase::getOpenedAt));
        Map<Long, List<HandlingRecord>> handlingByCase = handlingRecords(cases);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("patient", patientMap(patient));
        result.put("episode", episodeMap(episode));
        result.put("plans", plans.stream().map(this::planMap).toList());
        result.put("tasks", tasks.stream().map(task -> taskMap(task, submissions.get(task.getId()))).toList());
        result.put("observations", observations.stream().map(this::observationMap).toList());
        result.put("cases", cases.stream().map(value -> caseMap(value, handlingByCase)).toList());
        return result;
    }

    private List<FollowupCase> accessibleCases(ActorPrincipal actor, Set<Long> episodeIds) {
        List<FollowupCase> all = caseMapper.selectList(Wrappers.<FollowupCase>lambdaQuery()
                .eq(FollowupCase::getOrgId, actor.getOrgId()));
        if (actor.isAdminOrHead()) {
            return all;
        }
        return all.stream()
                .filter(value -> value.getAssigneeId().equals(actor.getStaffId())
                        || episodeIds.contains(value.getEpisodeId()))
                .toList();
    }

    private Map<Long, QuestionnaireSubmission> submissionsByTask(List<FollowupTask> tasks) {
        if (tasks.isEmpty()) {
            return Map.of();
        }
        List<Long> taskIds = tasks.stream().map(FollowupTask::getId).toList();
        return submissionMapper.selectList(Wrappers.<QuestionnaireSubmission>lambdaQuery()
                        .in(QuestionnaireSubmission::getTaskId, taskIds))
                .stream()
                .collect(Collectors.toMap(QuestionnaireSubmission::getTaskId, Function.identity()));
    }

    private Map<Long, QuestionnaireSubmission> submissionsByIds(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return submissionMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(QuestionnaireSubmission::getId, Function.identity()));
    }

    private Map<Long, List<HandlingRecord>> handlingRecords(List<FollowupCase> cases) {
        if (cases.isEmpty()) {
            return Map.of();
        }
        List<Long> caseIds = cases.stream().map(FollowupCase::getId).toList();
        List<HandlingRecord> records = handlingRecordMapper.selectList(Wrappers.<HandlingRecord>lambdaQuery()
                .in(HandlingRecord::getCaseId, caseIds)
                .orderByAsc(HandlingRecord::getCreatedAt));
        return records.stream().collect(Collectors.groupingBy(HandlingRecord::getCaseId));
    }

    private Map<Long, Patient> patientsById(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return patientMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Patient::getId, Function.identity()));
    }

    private Map<String, Object> patientMap(Patient patient) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", patient.getId());
        map.put("patientNo", patient.getPatientNo());
        map.put("name", patient.getName());
        map.put("gender", patient.getGender());
        map.put("birthDate", patient.getBirthDate());
        map.put("phoneMasked", patient.getPhoneMasked());
        return map;
    }

    private Map<String, Object> episodeMap(CareEpisode episode) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", episode.getId());
        map.put("deptId", episode.getDeptId());
        map.put("deptName", episode.getDeptName());
        map.put("episodeNo", episode.getEpisodeNo());
        map.put("diagnosisTag", episode.getDiagnosisTag());
        map.put("dischargeDate", episode.getDischargeDate());
        map.put("primaryNurseId", episode.getPrimaryNurseId());
        map.put("status", episode.getStatus());
        return map;
    }

    private Map<String, Object> planMap(FollowupPlan plan) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", plan.getId());
        map.put("name", plan.getName());
        map.put("templateVersion", plan.getTemplateVersion());
        map.put("startDate", plan.getStartDate());
        map.put("endDate", plan.getEndDate());
        map.put("status", plan.getStatus());
        return map;
    }

    private Map<String, Object> taskMap(FollowupTask task, QuestionnaireSubmission submission) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", task.getId());
        map.put("planId", task.getPlanId());
        map.put("nodeCode", task.getNodeCode());
        map.put("taskType", task.getTaskType());
        map.put("title", task.getTitle());
        map.put("formSchema", readJson(task.getFormSchemaJsonb()));
        map.put("dueAt", task.getDueAt());
        map.put("status", task.getStatus());
        map.put("completedAt", task.getCompletedAt());
        if (submission != null) {
            Map<String, Object> submissionMap = new LinkedHashMap<>();
            submissionMap.put("id", submission.getId());
            submissionMap.put("answers", readJson(submission.getAnswersJsonb()));
            submissionMap.put("freeText", submission.getFreeText());
            submissionMap.put("rulePriority", submission.getRulePriority());
            submissionMap.put("ruleHits", readJson(submission.getRuleHitsJsonb()));
            submissionMap.put("needsFollowup", submission.getNeedsFollowup());
            submissionMap.put("aiStatus", submission.getAiStatus());
            submissionMap.put("submittedAt", submission.getSubmittedAt());
            map.put("submission", submissionMap);
        } else {
            map.put("submission", null);
        }
        return map;
    }

    private Map<String, Object> observationMap(PatientObservation observation) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", observation.getId());
        map.put("metricCode", observation.getMetricCode());
        map.put("valueNum", observation.getValueNum());
        map.put("unit", observation.getUnit());
        map.put("measuredAt", observation.getMeasuredAt());
        return map;
    }

    private Map<String, Object> caseMap(
            FollowupCase followupCase,
            Map<Long, List<HandlingRecord>> handlingByCase
    ) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", followupCase.getId());
        map.put("sourceTaskId", followupCase.getSourceTaskId());
        map.put("sourceSubmissionId", followupCase.getSourceSubmissionId());
        map.put("triggerSource", followupCase.getTriggerSource());
        map.put("title", followupCase.getTitle());
        map.put("priority", followupCase.getPriority());
        map.put("status", followupCase.getStatus());
        map.put("assigneeId", followupCase.getAssigneeId());
        map.put("aiReviewStatus", followupCase.getAiReviewStatus());
        map.put("aiRejectReason", followupCase.getAiRejectReason());
        map.put("aiResult", readJson(followupCase.getAiResultJsonb()));
        map.put("nextFollowUpAt", followupCase.getNextFollowUpAt());
        map.put("openedAt", followupCase.getOpenedAt());
        map.put("closedAt", followupCase.getClosedAt());
        map.put("handlingRecords", handlingByCase.getOrDefault(followupCase.getId(), List.of()).stream()
                .map(this::handlingMap)
                .toList());
        return map;
    }

    private Map<String, Object> handlingMap(HandlingRecord record) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", record.getId());
        map.put("action", record.getAction());
        map.put("resultNote", record.getResultNote());
        map.put("nextFollowUpAt", record.getNextFollowUpAt());
        map.put("createdBy", record.getCreatedBy());
        map.put("createdAt", record.getCreatedAt());
        return map;
    }

    private int priorityRank(String priority) {
        return switch (priority) {
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            default -> 1;
        };
    }

    private int triggerRank(String triggerSource) {
        return switch (triggerSource) {
            case "RULE" -> 1;
            case "OVERDUE" -> 2;
            default -> 3;
        };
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
}
