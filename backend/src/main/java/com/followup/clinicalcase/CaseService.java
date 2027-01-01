package com.followup.clinicalcase;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.followup.audit.AuditService;
import com.followup.common.ApiException;
import com.followup.iam.ActorPrincipal;
import com.followup.patient.CareEpisode;
import com.followup.patient.CareEpisodeMapper;
import com.followup.patient.Patient;
import com.followup.patient.PatientMapper;
import com.followup.task.FollowupTask;
import com.followup.task.FollowupTaskMapper;
import com.followup.task.QuestionnaireSubmission;
import com.followup.task.QuestionnaireSubmissionMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CaseService {

    private static final Set<String> ACTIONS = Set.of("CONTACTED", "NO_ANSWER", "RESCHEDULED", "CLOSED");
    private static final Set<String> AI_DECISIONS = Set.of("CONFIRMED", "REJECTED");
    private static final Set<String> REJECT_REASONS = Set.of(
            "FALSE_POSITIVE",
            "MISSED_SYMPTOM",
            "INACCURATE_SUMMARY",
            "IRRELEVANT_EVIDENCE"
    );

    private final FollowupCaseMapper caseMapper;
    private final CareEpisodeMapper episodeMapper;
    private final PatientMapper patientMapper;
    private final FollowupTaskMapper taskMapper;
    private final QuestionnaireSubmissionMapper submissionMapper;
    private final HandlingRecordMapper handlingRecordMapper;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public CaseService(
            FollowupCaseMapper caseMapper,
            CareEpisodeMapper episodeMapper,
            PatientMapper patientMapper,
            FollowupTaskMapper taskMapper,
            QuestionnaireSubmissionMapper submissionMapper,
            HandlingRecordMapper handlingRecordMapper,
            AuditService auditService,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.caseMapper = caseMapper;
        this.episodeMapper = episodeMapper;
        this.patientMapper = patientMapper;
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.handlingRecordMapper = handlingRecordMapper;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public Map<String, Object> detail(ActorPrincipal actor, Long caseId) {
        CaseContext context = load(actor, caseId);
        Patient patient = patientMapper.selectById(context.followupCase().getPatientId());
        FollowupTask task = taskMapper.selectById(context.followupCase().getSourceTaskId());
        QuestionnaireSubmission submission = submissionMapper.selectOne(
                Wrappers.<QuestionnaireSubmission>lambdaQuery()
                        .eq(QuestionnaireSubmission::getTaskId, context.followupCase().getSourceTaskId())
                        .last("LIMIT 1")
        );
        List<HandlingRecord> handlingRecords = handlingRecordMapper.selectList(
                Wrappers.<HandlingRecord>lambdaQuery()
                        .eq(HandlingRecord::getCaseId, caseId)
                        .orderByAsc(HandlingRecord::getCreatedAt)
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("case", caseMap(context.followupCase()));
        result.put("patient", patient == null ? null : patientMap(patient));
        result.put("episode", episodeMap(context.episode()));
        result.put("task", task == null ? null : taskMap(task));
        result.put("submission", submission == null ? null : submissionMap(submission));
        result.put("handlingRecords", handlingRecords.stream().map(this::handlingMap).toList());
        return result;
    }

    @Transactional
    public Map<String, Object> handle(
            ActorPrincipal actor,
            Long caseId,
            CaseDtos.HandleRequest request
    ) {
        CaseContext context = load(actor, caseId);
        FollowupCase followupCase = context.followupCase();
        if ("RESOLVED".equals(followupCase.getStatus())) {
            throw ApiException.badRequest("事项已关闭，不能再次处置");
        }
        String action = request.action().trim().toUpperCase();
        if (!ACTIONS.contains(action)) {
            throw ApiException.badRequest("不支持的处置动作");
        }
        Instant now = clock.instant();
        if ("RESCHEDULED".equals(action)) {
            if (request.nextFollowUpAt() == null) {
                throw ApiException.badRequest("改期必须填写下次跟进时间");
            }
            if (!request.nextFollowUpAt().isAfter(now)) {
                throw ApiException.badRequest("下次跟进时间必须晚于当前时间");
            }
        }

        HandlingRecord record = new HandlingRecord();
        record.setOrgId(followupCase.getOrgId());
        record.setCaseId(caseId);
        record.setAction(action);
        record.setResultNote(request.resultNote().trim());
        record.setNextFollowUpAt("RESCHEDULED".equals(action) ? request.nextFollowUpAt() : null);
        record.setCreatedBy(actor.getStaffId());
        record.setCreatedAt(now);
        handlingRecordMapper.insert(record);

        if ("CONTACTED".equals(action) || "NO_ANSWER".equals(action)) {
            followupCase.setStatus("IN_PROGRESS");
        } else if ("RESCHEDULED".equals(action)) {
            followupCase.setStatus("IN_PROGRESS");
            followupCase.setNextFollowUpAt(request.nextFollowUpAt());
        } else if ("CLOSED".equals(action)) {
            followupCase.setStatus("RESOLVED");
            followupCase.setClosedAt(now);
        }
        followupCase.setUpdatedAt(now);
        caseMapper.updateById(followupCase);

        auditService.log(actor, "CASE_HANDLE", "CASE", caseId, Map.of(
                "action", action,
                "handlingRecordId", record.getId(),
                "status", followupCase.getStatus()
        ));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("caseId", caseId);
        result.put("status", followupCase.getStatus());
        result.put("handlingRecordId", record.getId());
        result.put("nextFollowUpAt", followupCase.getNextFollowUpAt());
        return result;
    }

    @Transactional
    public Map<String, Object> reviewAi(
            ActorPrincipal actor,
            Long caseId,
            CaseDtos.ReviewAiRequest request
    ) {
        CaseContext context = load(actor, caseId);
        FollowupCase followupCase = context.followupCase();
        if (!"PENDING".equals(followupCase.getAiReviewStatus())
                || followupCase.getAiResultJsonb() == null) {
            throw ApiException.badRequest("当前事项没有待确认的 AI 建议");
        }
        String decision = request.decision().trim().toUpperCase();
        if (!AI_DECISIONS.contains(decision)) {
            throw ApiException.badRequest("decision 只支持 CONFIRMED / REJECTED");
        }
        String rejectReason = request.rejectReason() == null ? null : request.rejectReason().trim();
        if ("REJECTED".equals(decision)) {
            if (rejectReason == null || rejectReason.isBlank()) {
                throw ApiException.badRequest("驳回 AI 建议必须填写 rejectReason");
            }
            rejectReason = rejectReason.toUpperCase();
            if (!REJECT_REASONS.contains(rejectReason)) {
                throw ApiException.badRequest(
                        "rejectReason 只支持 FALSE_POSITIVE / MISSED_SYMPTOM / INACCURATE_SUMMARY / IRRELEVANT_EVIDENCE"
                );
            }
        } else {
            rejectReason = null;
        }
        followupCase.setAiReviewStatus(decision);
        followupCase.setAiRejectReason(rejectReason);
        followupCase.setUpdatedAt(clock.instant());
        caseMapper.updateById(followupCase);
        auditService.log(actor, "AI_REVIEW", "CASE", caseId, Map.of(
                "decision", decision,
                "rejectReason", rejectReason == null ? "" : rejectReason
        ));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("caseId", caseId);
        result.put("aiReviewStatus", followupCase.getAiReviewStatus());
        result.put("caseStatus", followupCase.getStatus());
        return result;
    }

    private CaseContext load(ActorPrincipal actor, Long caseId) {
        FollowupCase followupCase = caseMapper.selectById(caseId);
        if (followupCase == null) {
            throw ApiException.notFound("异常事项不存在");
        }
        CareEpisode episode = episodeMapper.selectById(followupCase.getEpisodeId());
        if (episode == null) {
            throw ApiException.notFound("就诊周期不存在");
        }
        assertCaseAccess(actor, followupCase, episode);
        return new CaseContext(followupCase, episode);
    }

    private void assertCaseAccess(ActorPrincipal actor, FollowupCase followupCase, CareEpisode episode) {
        if (actor == null || !actor.isStaff()) {
            throw ApiException.forbidden("仅医护人员可访问");
        }
        if (!Objects.equals(actor.getOrgId(), followupCase.getOrgId())
                || !Objects.equals(actor.getOrgId(), episode.getOrgId())) {
            throw ApiException.forbidden("无权访问该异常事项");
        }
        if (actor.isAdminOrHead()) {
            return;
        }
        if (!Objects.equals(actor.getStaffId(), followupCase.getAssigneeId())
                && !Objects.equals(actor.getStaffId(), episode.getPrimaryNurseId())) {
            throw ApiException.forbidden("无权访问该异常事项");
        }
    }

    private Map<String, Object> patientMap(Patient patient) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", patient.getId());
        map.put("patientNo", patient.getPatientNo());
        map.put("name", patient.getName());
        map.put("phoneMasked", patient.getPhoneMasked());
        return map;
    }

    private Map<String, Object> episodeMap(CareEpisode episode) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", episode.getId());
        map.put("episodeNo", episode.getEpisodeNo());
        map.put("deptName", episode.getDeptName());
        map.put("diagnosisTag", episode.getDiagnosisTag());
        map.put("dischargeDate", episode.getDischargeDate());
        map.put("status", episode.getStatus());
        return map;
    }

    private Map<String, Object> taskMap(FollowupTask task) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", task.getId());
        map.put("nodeCode", task.getNodeCode());
        map.put("taskType", task.getTaskType());
        map.put("formSchema", readJson(task.getFormSchemaJsonb()));
        map.put("title", task.getTitle());
        map.put("status", task.getStatus());
        return map;
    }

    private Map<String, Object> caseMap(FollowupCase followupCase) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", followupCase.getId());
        map.put("episodeId", followupCase.getEpisodeId());
        map.put("patientId", followupCase.getPatientId());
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
        return map;
    }

    private Map<String, Object> submissionMap(QuestionnaireSubmission submission) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", submission.getId());
        map.put("answers", readJson(submission.getAnswersJsonb()));
        map.put("freeText", submission.getFreeText());
        map.put("rulePriority", submission.getRulePriority());
        map.put("ruleHits", readJson(submission.getRuleHitsJsonb()));
        map.put("needsFollowup", submission.getNeedsFollowup());
        map.put("aiStatus", submission.getAiStatus());
        map.put("submittedAt", submission.getSubmittedAt());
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

    private record CaseContext(FollowupCase followupCase, CareEpisode episode) {
    }
}
