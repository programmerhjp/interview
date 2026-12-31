package com.followup.demo;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.followup.ai.AiRun;
import com.followup.ai.AiRunMapper;
import com.followup.clinicalcase.FollowupCase;
import com.followup.clinicalcase.FollowupCaseMapper;
import com.followup.clinicalcase.HandlingRecord;
import com.followup.clinicalcase.HandlingRecordMapper;
import com.followup.common.TimeZones;
import com.followup.iam.PatientAccount;
import com.followup.iam.PatientAccountMapper;
import com.followup.iam.StaffUser;
import com.followup.iam.StaffUserMapper;
import com.followup.patient.CareEpisode;
import com.followup.patient.CareEpisodeMapper;
import com.followup.patient.Patient;
import com.followup.patient.PatientMapper;
import com.followup.plan.FollowupPlan;
import com.followup.plan.FollowupPlanMapper;
import com.followup.rule.RuleEvaluation;
import com.followup.rule.RuleEvaluator;
import com.followup.task.FollowupTask;
import com.followup.task.FollowupTaskMapper;
import com.followup.task.PatientObservation;
import com.followup.task.PatientObservationMapper;
import com.followup.task.QuestionnaireSubmission;
import com.followup.task.QuestionnaireSubmissionMapper;
import com.followup.template.FollowupTemplate;
import com.followup.template.FollowupTemplateMapper;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("demo")
public class DemoSeedService {

    private static final Logger log = LoggerFactory.getLogger(DemoSeedService.class);
    private static final List<String> TABLE_NAMES = List.of(
            "staff_user", "patient", "patient_account", "care_episode", "template",
            "followup_plan", "followup_task", "questionnaire_submission",
            "patient_observation", "followup_case", "handling_record", "ai_run", "audit_log"
    );

    private static final String AI_SAMPLE_RESULT = """
            {
              "priority": "high",
              "needs_followup": true,
              "summary": "患者自述夜间胸闷、气短、睡眠差，白天精神不佳，需人工电话核实。",
              "evidence": [
                { "quote": "晚上总觉得胸口闷喘不过气，睡不好" }
              ],
              "suggested_action": "phone_verify",
              "demoSample": true
            }
            """;

    private final StaffUserMapper staffUserMapper;
    private final PatientAccountMapper patientAccountMapper;
    private final PatientMapper patientMapper;
    private final CareEpisodeMapper episodeMapper;
    private final FollowupTemplateMapper templateMapper;
    private final FollowupPlanMapper planMapper;
    private final FollowupTaskMapper taskMapper;
    private final QuestionnaireSubmissionMapper submissionMapper;
    private final PatientObservationMapper observationMapper;
    private final FollowupCaseMapper caseMapper;
    private final HandlingRecordMapper handlingRecordMapper;
    private final AiRunMapper aiRunMapper;
    private final PasswordEncoder passwordEncoder;
    private final RuleEvaluator ruleEvaluator;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final JdbcTemplate jdbcTemplate;
    private final String demoPassword;

    public DemoSeedService(
            StaffUserMapper staffUserMapper,
            PatientAccountMapper patientAccountMapper,
            PatientMapper patientMapper,
            CareEpisodeMapper episodeMapper,
            FollowupTemplateMapper templateMapper,
            FollowupPlanMapper planMapper,
            FollowupTaskMapper taskMapper,
            QuestionnaireSubmissionMapper submissionMapper,
            PatientObservationMapper observationMapper,
            FollowupCaseMapper caseMapper,
            HandlingRecordMapper handlingRecordMapper,
            AiRunMapper aiRunMapper,
            PasswordEncoder passwordEncoder,
            RuleEvaluator ruleEvaluator,
            ObjectMapper objectMapper,
            Clock clock,
            JdbcTemplate jdbcTemplate,
            @Value("${app.demo.password:Demo@123456}") String demoPassword
    ) {
        this.staffUserMapper = staffUserMapper;
        this.patientAccountMapper = patientAccountMapper;
        this.patientMapper = patientMapper;
        this.episodeMapper = episodeMapper;
        this.templateMapper = templateMapper;
        this.planMapper = planMapper;
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.observationMapper = observationMapper;
        this.caseMapper = caseMapper;
        this.handlingRecordMapper = handlingRecordMapper;
        this.aiRunMapper = aiRunMapper;
        this.passwordEncoder = passwordEncoder;
        this.ruleEvaluator = ruleEvaluator;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.jdbcTemplate = jdbcTemplate;
        this.demoPassword = demoPassword;
    }

    @Transactional
    public void reset() {
        truncateAll();
        String passwordHash = passwordEncoder.encode(demoPassword);
        StaffUser nurse1 = createStaff("nurse01", "林晓梅", "NURSE", passwordHash);
        StaffUser nurse2 = createStaff("nurse02", "周敏", "NURSE", passwordHash);
        createStaff("admin01", "系统管理员", "ADMIN", passwordHash);

        JsonNode nodes = readTemplateNodes();
        createTemplate(nodes);
        LocalDate today = LocalDate.now(clock.withZone(TimeZones.BUSINESS));

        Patient p1 = createPatient("PT20260001", "张建国", "MALE", "1958-03-12", "138****1001");
        Patient p2 = createPatient("PT20260002", "李秀英", "FEMALE", "1962-07-21", "138****1002");
        Patient p3 = createPatient("PT20260003", "王志强", "MALE", "1955-11-02", "138****1003");
        Patient p4 = createPatient("PT20260004", "陈美华", "FEMALE", "1968-01-18", "138****1004");
        Patient p5 = createPatient("PT20260005", "赵国庆", "MALE", "1960-09-09", "138****1005");
        Patient p6 = createPatient("PT20260006", "孙桂兰", "FEMALE", "1957-05-30", "138****1006");
        Patient p7 = createPatient("PT20260007", "吴明远", "MALE", "1949-12-15", "138****1007");
        Patient p8 = createPatient("PT20260008", "郑淑芬", "FEMALE", "1971-06-08", "138****1008");
        Patient p9 = createPatient("PT20260009", "刘建军", "MALE", "1966-02-20", "138****1009");
        Patient p10 = createPatient("PT20260010", "黄丽娟", "FEMALE", "1973-10-25", "138****1010");
        createPatientAccount(p1, "patient01", passwordHash);

        CareEpisode e1 = createEpisode("EP20260001", p1, nurse1, today.minusDays(1), "冠脉介入术后");
        CareEpisode e2 = createEpisode("EP20260002", p2, nurse1, today.minusDays(2), "冠脉介入术后");
        CareEpisode e3 = createEpisode("EP20260003", p3, nurse1, today.minusDays(2), "骨科关节置换术后");
        CareEpisode e4 = createEpisode("EP20260004", p4, nurse1, today.minusDays(4), "慢性心衰随访");
        CareEpisode e5 = createEpisode("EP20260005", p5, nurse1, today.minusDays(2), "冠脉介入术后");
        CareEpisode e6 = createEpisode("EP20260006", p6, nurse1, today.minusDays(3), "骨科关节置换术后");
        CareEpisode e7 = createEpisode("EP20260007", p7, nurse1, today.minusDays(8), "冠脉介入术后");
        CareEpisode e8 = createEpisode("EP20260008", p8, nurse1, today, "慢病综合随访");
        createEpisode("EP20260009", p9, nurse2, today.minusDays(2), "冠脉介入术后");
        createEpisode("EP20260010", p10, nurse2, today.minusDays(1), "术后康复随访");

        SeedPlan plan1 = createPlan(e1, today.minusDays(1), "ACTIVE", Map.of(), nodes);
        SeedPlan plan2 = createPlan(e2, today.minusDays(2), "ACTIVE", Map.of("D1_SYMPTOM", "COMPLETED"), nodes);
        SeedPlan plan3 = createPlan(e3, today.minusDays(2), "ACTIVE", Map.of("D1_SYMPTOM", "OVERDUE"), nodes);
        SeedPlan plan4 = createPlan(e4, today.minusDays(4), "ACTIVE",
                Map.of("D1_SYMPTOM", "COMPLETED", "D3_CHECKIN", "COMPLETED"), nodes);
        SeedPlan plan5 = createPlan(e5, today.minusDays(2), "ACTIVE", Map.of("D1_SYMPTOM", "COMPLETED"), nodes);
        SeedPlan plan6 = createPlan(e6, today.minusDays(3), "ACTIVE", Map.of("D1_SYMPTOM", "COMPLETED"), nodes);
        SeedPlan plan7 = createPlan(e7, today.minusDays(8), "COMPLETED",
                Map.of("D1_SYMPTOM", "COMPLETED", "D3_CHECKIN", "COMPLETED", "D7_REVIEW", "COMPLETED"), nodes);

        seedPatientTwo(plan2, e2);
        seedPatientThree(plan3, e3);
        seedPatientFour(plan4, e4);
        seedPatientFive(plan5, e5);
        seedPatientSix(plan6);
        seedPatientSeven(plan7, e7);

        log.info("Demo data reset complete: patients=10, staff=3, nurse01Patients=8, nurse02Patients=2");
    }

    private void seedPatientTwo(SeedPlan plan, CareEpisode episode) {
        FollowupTask task = plan.tasks().get("D1_SYMPTOM");
        JsonNode answers = json("""
                {"temperature":38.6,"painScore":4,"symptoms":["bleeding"],"medicationAdherence":"yes"}
                """);
        SeedSubmission submission = submit(task, answers,
                "昨晚开始伤口有渗液，今天发烧到38.6度，有些担心。", "SKIPPED");
        createRuleCase(submission, episode, "OPEN", null);
    }

    private void seedPatientThree(SeedPlan plan, CareEpisode episode) {
        FollowupTask task = plan.tasks().get("D1_SYMPTOM");
        Instant openedAt = task.getDueAt().plus(Duration.ofMinutes(5));
        createOverdueCase(task, episode, openedAt);
    }

    private void seedPatientFour(SeedPlan plan, CareEpisode episode) {
        SeedSubmission day1 = submit(plan.tasks().get("D1_SYMPTOM"), json("""
                {"temperature":36.6,"painScore":3,"symptoms":["none"],"medicationAdherence":"yes"}
                """), null, "SKIPPED");
        SeedSubmission day3 = submit(plan.tasks().get("D3_CHECKIN"), json("""
                {"temperature":36.8,"bpSys":168,"bpDia":102,"weight":62.0}
                """), null, "SKIPPED");
        FollowupCase followupCase = createRuleCase(day3, episode, "IN_PROGRESS", null);
        createHandling(followupCase, "NO_ANSWER", "电话未接通，已发送站内提醒，计划再次联系。",
                followupCase.getOpenedAt().plus(Duration.ofMinutes(30)), episode.getPrimaryNurseId());
    }

    private void seedPatientFive(SeedPlan plan, CareEpisode episode) {
        FollowupTask task = plan.tasks().get("D1_SYMPTOM");
        SeedSubmission submission = submit(task, json("""
                {"temperature":36.9,"painScore":2,"symptoms":["none"],"medicationAdherence":"yes"}
                """), "晚上总觉得胸口闷喘不过气，睡不好，白天也没精神。", "DONE");
        FollowupCase followupCase = createAiCase(submission, episode);
        createAiRun(submission, followupCase);
    }

    private void seedPatientSix(SeedPlan plan) {
        submit(plan.tasks().get("D1_SYMPTOM"), json("""
                {"temperature":36.7,"painScore":2,"symptoms":["none"],"medicationAdherence":"yes"}
                """), null, "SKIPPED");
    }

    private void seedPatientSeven(SeedPlan plan, CareEpisode episode) {
        SeedSubmission submission = submit(plan.tasks().get("D1_SYMPTOM"), json("""
                {"temperature":38.5,"painScore":6,"symptoms":["bleeding"],"medicationAdherence":"yes"}
                """), "伤口有点渗液，感觉有些发热。", "SKIPPED");
        submit(plan.tasks().get("D3_CHECKIN"), json("""
                {"temperature":36.6,"bpSys":122,"bpDia":78,"weight":61.0}
                """), null, "SKIPPED");
        submit(plan.tasks().get("D7_REVIEW"), json("""
                {"temperature":36.7,"painScore":2,"recoveryFeel":"good","symptoms":["none"]}
                """), null, "SKIPPED");
        FollowupCase followupCase = createRuleCase(submission, episode, "RESOLVED", null);
        Instant openedAt = followupCase.getOpenedAt();
        createHandling(followupCase, "CONTACTED", "已电话联系患者本人，核对体温及伤口情况。",
                openedAt.plus(Duration.ofHours(2)), episode.getPrimaryNurseId());
        createHandling(followupCase, "CLOSED", "已完成本次电话回访并结案。",
                openedAt.plus(Duration.ofHours(12)), episode.getPrimaryNurseId());
    }

    private StaffUser createStaff(String username, String displayName, String role, String passwordHash) {
        StaffUser staff = new StaffUser();
        staff.setOrgId(1L);
        staff.setDeptId(1L);
        staff.setUsername(username);
        staff.setPasswordHash(passwordHash);
        staff.setDisplayName(displayName);
        staff.setRole(role);
        staff.setEnabled(true);
        staffUserMapper.insert(staff);
        return staff;
    }

    private Patient createPatient(
            String patientNo,
            String name,
            String gender,
            String birthDate,
            String phoneMasked
    ) {
        Patient patient = new Patient();
        patient.setOrgId(1L);
        patient.setPatientNo(patientNo);
        patient.setName(name);
        patient.setGender(gender);
        patient.setBirthDate(LocalDate.parse(birthDate));
        patient.setPhoneMasked(phoneMasked);
        patientMapper.insert(patient);
        return patient;
    }

    private void createPatientAccount(Patient patient, String identifier, String passwordHash) {
        PatientAccount account = new PatientAccount();
        account.setOrgId(1L);
        account.setPatientId(patient.getId());
        account.setAuthType("PASSWORD");
        account.setIdentifier(identifier);
        account.setPasswordHash(passwordHash);
        account.setRelation("SELF");
        account.setEnabled(true);
        patientAccountMapper.insert(account);
    }

    private CareEpisode createEpisode(
            String episodeNo,
            Patient patient,
            StaffUser nurse,
            LocalDate dischargeDate,
            String diagnosisTag
    ) {
        CareEpisode episode = new CareEpisode();
        episode.setOrgId(1L);
        episode.setDeptId(1L);
        episode.setDeptName("心内科");
        episode.setPatientId(patient.getId());
        episode.setEpisodeNo(episodeNo);
        episode.setDiagnosisTag(diagnosisTag);
        episode.setDischargeDate(dischargeDate);
        episode.setPrimaryNurseId(nurse.getId());
        episode.setStatus("ACTIVE");
        episodeMapper.insert(episode);
        return episode;
    }

    private void createTemplate(JsonNode nodes) {
        FollowupTemplate template = new FollowupTemplate();
        template.setOrgId(1L);
        template.setCode("DISCHARGE_7D");
        template.setName("出院后 7 天基础随访");
        template.setVersion(1);
        template.setSchemaJsonb(jsonNodeToString(nodes));
        template.setActive(true);
        templateMapper.insert(template);
    }

    private SeedPlan createPlan(
            CareEpisode episode,
            LocalDate startDate,
            String planStatus,
            Map<String, String> statusOverrides,
            JsonNode nodes
    ) {
        int maxOffset = 0;
        for (JsonNode node : nodes) {
            maxOffset = Math.max(maxOffset, node.path("offsetDays").asInt(0));
        }
        FollowupTemplate template = templateMapper.selectOne(Wrappers.<FollowupTemplate>lambdaQuery()
                .eq(FollowupTemplate::getCode, "DISCHARGE_7D")
                .eq(FollowupTemplate::getVersion, 1)
                .last("LIMIT 1"));
        FollowupPlan plan = new FollowupPlan();
        plan.setOrgId(1L);
        plan.setEpisodeId(episode.getId());
        plan.setPatientId(episode.getPatientId());
        plan.setTemplateId(template.getId());
        plan.setTemplateVersion(template.getVersion());
        plan.setName(template.getName());
        plan.setStartDate(startDate);
        plan.setEndDate(startDate.plusDays(maxOffset));
        plan.setStatus(planStatus);
        plan.setCreatedBy(episode.getPrimaryNurseId());
        planMapper.insert(plan);

        Instant now = clock.instant();
        Map<String, FollowupTask> tasks = new LinkedHashMap<>();
        for (JsonNode node : nodes) {
            String nodeCode = node.path("nodeCode").asText();
            int offsetDays = node.path("offsetDays").asInt(0);
            Instant dueAt = startDate.plusDays(offsetDays)
                    .atTime(LocalTime.of(23, 59, 59))
                    .atZone(TimeZones.BUSINESS)
                    .toInstant();
            String status = statusOverrides.get(nodeCode);
            if (status == null) {
                status = dueAt.isBefore(now) ? "OVERDUE" : "PENDING";
            }
            FollowupTask task = new FollowupTask();
            task.setOrgId(1L);
            task.setPlanId(plan.getId());
            task.setEpisodeId(episode.getId());
            task.setPatientId(episode.getPatientId());
            task.setNodeCode(nodeCode);
            task.setTaskType(node.path("taskType").asText("QUESTIONNAIRE"));
            task.setTitle(node.path("title").asText(nodeCode));
            task.setFormSchemaJsonb(node.toString());
            task.setDueAt(dueAt);
            task.setStatus(status);
            if ("COMPLETED".equals(status)) {
                task.setCompletedAt(dueAt.minus(Duration.ofHours(1)));
            }
            taskMapper.insert(task);
            tasks.put(nodeCode, task);
        }
        return new SeedPlan(plan, tasks);
    }

    private SeedSubmission submit(
            FollowupTask task,
            JsonNode answers,
            String freeText,
            String aiStatus
    ) {
        RuleEvaluation evaluation = ruleEvaluator.evaluate(answers);
        Instant submittedAt = task.getDueAt().minus(Duration.ofHours(1));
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
        submission.setSubmittedAt(submittedAt);
        submissionMapper.insert(submission);

        addObservation(task, submission.getId(), answers, "temperature", "TEMP", "℃", submittedAt);
        addObservation(task, submission.getId(), answers, "bpSys", "BP_SYS", "mmHg", submittedAt);
        addObservation(task, submission.getId(), answers, "bpDia", "BP_DIA", "mmHg", submittedAt);
        addObservation(task, submission.getId(), answers, "weight", "WEIGHT", "kg", submittedAt);
        addObservation(task, submission.getId(), answers, "painScore", "PAIN_SCORE", "分", submittedAt);

        task.setStatus("COMPLETED");
        task.setCompletedAt(submittedAt);
        task.setUpdatedAt(submittedAt);
        taskMapper.updateById(task);
        return new SeedSubmission(submission, evaluation);
    }

    private void addObservation(
            FollowupTask task,
            Long submissionId,
            JsonNode answers,
            String key,
            String code,
            String unit,
            Instant measuredAt
    ) {
        JsonNode value = answers.get(key);
        if (value == null || !value.isNumber()) {
            return;
        }
        PatientObservation observation = new PatientObservation();
        observation.setOrgId(task.getOrgId());
        observation.setPatientId(task.getPatientId());
        observation.setEpisodeId(task.getEpisodeId());
        observation.setSubmissionId(submissionId);
        observation.setMetricCode(code);
        observation.setValueNum(value.decimalValue());
        observation.setUnit(unit);
        observation.setMeasuredAt(measuredAt);
        observationMapper.insert(observation);
    }

    private FollowupCase createRuleCase(
            SeedSubmission seedSubmission,
            CareEpisode episode,
            String status,
            Instant closedAt
    ) {
        FollowupCase followupCase = new FollowupCase();
        followupCase.setOrgId(1L);
        followupCase.setDeptId(episode.getDeptId());
        followupCase.setEpisodeId(episode.getId());
        followupCase.setPatientId(episode.getPatientId());
        followupCase.setSourceTaskId(seedSubmission.submission().getTaskId());
        followupCase.setSourceSubmissionId(seedSubmission.submission().getId());
        followupCase.setTriggerSource("RULE");
        followupCase.setTitle(truncate("规则红线：" + seedSubmission.evaluation().hits().get(0).reason(), 128));
        followupCase.setPriority(seedSubmission.evaluation().priority());
        followupCase.setStatus(status);
        followupCase.setAssigneeId(episode.getPrimaryNurseId());
        followupCase.setAiReviewStatus("NONE");
        followupCase.setOpenedAt(seedSubmission.submission().getSubmittedAt().plus(Duration.ofMinutes(1)));
        if ("RESOLVED".equals(status)) {
            Instant resolvedAt = seedSubmission.submission().getSubmittedAt().plus(Duration.ofHours(12));
            followupCase.setClosedAt(resolvedAt);
            followupCase.setUpdatedAt(resolvedAt);
        } else {
            followupCase.setUpdatedAt(seedSubmission.submission().getSubmittedAt());
        }
        caseMapper.insert(followupCase);
        return followupCase;
    }

    private FollowupCase createOverdueCase(FollowupTask task, CareEpisode episode, Instant openedAt) {
        FollowupCase followupCase = new FollowupCase();
        followupCase.setOrgId(task.getOrgId());
        followupCase.setDeptId(episode.getDeptId());
        followupCase.setEpisodeId(episode.getId());
        followupCase.setPatientId(episode.getPatientId());
        followupCase.setSourceTaskId(task.getId());
        followupCase.setTriggerSource("OVERDUE");
        followupCase.setTitle(truncate("任务逾期未完成：" + task.getTitle(), 128));
        followupCase.setPriority("MEDIUM");
        followupCase.setStatus("OPEN");
        followupCase.setAssigneeId(episode.getPrimaryNurseId());
        followupCase.setAiReviewStatus("NONE");
        followupCase.setOpenedAt(openedAt);
        followupCase.setUpdatedAt(openedAt);
        caseMapper.insert(followupCase);
        return followupCase;
    }

    private FollowupCase createAiCase(SeedSubmission seedSubmission, CareEpisode episode) {
        FollowupCase followupCase = new FollowupCase();
        followupCase.setOrgId(1L);
        followupCase.setDeptId(episode.getDeptId());
        followupCase.setEpisodeId(episode.getId());
        followupCase.setPatientId(episode.getPatientId());
        followupCase.setSourceTaskId(seedSubmission.submission().getTaskId());
        followupCase.setSourceSubmissionId(seedSubmission.submission().getId());
        followupCase.setTriggerSource("AI");
        followupCase.setTitle("AI 建议：胸闷气短主诉待人工核实");
        followupCase.setPriority("HIGH");
        followupCase.setStatus("OPEN");
        followupCase.setAssigneeId(episode.getPrimaryNurseId());
        followupCase.setAiReviewStatus("PENDING");
        followupCase.setAiResultJsonb(AI_SAMPLE_RESULT);
        Instant openedAt = seedSubmission.submission().getSubmittedAt().plus(Duration.ofMinutes(1));
        followupCase.setOpenedAt(openedAt);
        followupCase.setUpdatedAt(openedAt);
        caseMapper.insert(followupCase);
        return followupCase;
    }

    private void createAiRun(SeedSubmission seedSubmission, FollowupCase followupCase) {
        AiRun run = new AiRun();
        run.setOrgId(1L);
        run.setSubmissionId(seedSubmission.submission().getId());
        run.setPurpose("FEEDBACK_SUMMARY");
        run.setProvider("demo-precomputed");
        run.setModel("precomputed-sample");
        run.setPromptVersion("demo-v1");
        run.setInputDigest(sha256(seedSubmission.submission().getFreeText()));
        run.setOutputJsonb(AI_SAMPLE_RESULT);
        run.setEvidenceValid(true);
        run.setStatus("SUCCESS");
        run.setLatencyMs(0);
        run.setCreatedAt(followupCase.getOpenedAt());
        aiRunMapper.insert(run);
    }

    private void createHandling(
            FollowupCase followupCase,
            String action,
            String resultNote,
            Instant createdAt,
            Long createdBy
    ) {
        HandlingRecord record = new HandlingRecord();
        record.setOrgId(followupCase.getOrgId());
        record.setCaseId(followupCase.getId());
        record.setAction(action);
        record.setResultNote(resultNote);
        record.setCreatedBy(createdBy);
        record.setCreatedAt(createdAt);
        handlingRecordMapper.insert(record);
    }

    private JsonNode readTemplateNodes() {
        try (InputStream inputStream = new ClassPathResource("seed/template-discharge-7d.json").getInputStream()) {
            String json = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            JsonNode root = objectMapper.readTree(json);
            return root.get("nodes");
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read seed template", exception);
        }
    }

    private JsonNode json(String value) {
        try {
            return objectMapper.readTree(value);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String jsonNodeToString(JsonNode nodes) {
        try {
            return objectMapper.writeValueAsString(Map.of("nodes", nodes));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private void truncateAll() {
        jdbcTemplate.execute("TRUNCATE TABLE " + String.join(", ", TABLE_NAMES)
                + " RESTART IDENTITY CASCADE");
    }

    private record SeedPlan(FollowupPlan plan, Map<String, FollowupTask> tasks) {
    }

    private record SeedSubmission(QuestionnaireSubmission submission, RuleEvaluation evaluation) {
    }
}
