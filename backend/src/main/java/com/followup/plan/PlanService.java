package com.followup.plan;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.followup.audit.AuditService;
import com.followup.common.ApiException;
import com.followup.common.TimeZones;
import com.followup.iam.ActorPrincipal;
import com.followup.patient.AccessService;
import com.followup.patient.CareEpisode;
import com.followup.task.FollowupTask;
import com.followup.task.FollowupTaskMapper;
import com.followup.task.OverdueTransitionService;
import com.followup.template.FollowupTemplate;
import com.followup.template.FollowupTemplateMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanService {

    private final AccessService accessService;
    private final FollowupTemplateMapper templateMapper;
    private final FollowupPlanMapper planMapper;
    private final FollowupTaskMapper taskMapper;
    private final OverdueTransitionService overdueTransitionService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public PlanService(
            AccessService accessService,
            FollowupTemplateMapper templateMapper,
            FollowupPlanMapper planMapper,
            FollowupTaskMapper taskMapper,
            OverdueTransitionService overdueTransitionService,
            AuditService auditService,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.accessService = accessService;
        this.templateMapper = templateMapper;
        this.planMapper = planMapper;
        this.taskMapper = taskMapper;
        this.overdueTransitionService = overdueTransitionService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public PlanDtos.PlanCreateResponse createPlan(ActorPrincipal actor, PlanDtos.PlanCreateRequest request) {
        CareEpisode episode = accessService.requireEpisodeAccess(actor, request.episodeId());
        FollowupTemplate template = templateMapper.selectOne(Wrappers.<FollowupTemplate>lambdaQuery()
                .eq(FollowupTemplate::getOrgId, actor.getOrgId())
                .eq(FollowupTemplate::getCode, request.templateCode())
                .eq(FollowupTemplate::getActive, true)
                .orderByDesc(FollowupTemplate::getVersion)
                .last("LIMIT 1"));
        if (template == null) {
            throw ApiException.notFound("随访模板不存在或未启用");
        }

        JsonNode nodes = readNodes(template.getSchemaJsonb());
        int maxOffset = 0;
        for (JsonNode node : nodes) {
            maxOffset = Math.max(maxOffset, node.path("offsetDays").asInt(0));
        }
        LocalDate endDate = request.startDate().plusDays(maxOffset);

        FollowupPlan plan = new FollowupPlan();
        plan.setOrgId(actor.getOrgId());
        plan.setEpisodeId(episode.getId());
        plan.setPatientId(episode.getPatientId());
        plan.setTemplateId(template.getId());
        plan.setTemplateVersion(template.getVersion());
        plan.setName(template.getName());
        plan.setStartDate(request.startDate());
        plan.setEndDate(endDate);
        plan.setStatus("ACTIVE");
        plan.setCreatedBy(actor.getStaffId());
        planMapper.insert(plan);

        Instant now = clock.instant();
        List<PlanDtos.TaskBrief> taskBriefs = new ArrayList<>();
        for (JsonNode node : nodes) {
            String nodeCode = node.path("nodeCode").asText();
            int offsetDays = node.path("offsetDays").asInt(0);
            LocalDate dueDate = request.startDate().plusDays(offsetDays);
            java.time.Instant dueAt = dueDate.atTime(LocalTime.of(23, 59, 59))
                    .atZone(TimeZones.BUSINESS)
                    .toInstant();

            FollowupTask task = new FollowupTask();
            task.setOrgId(actor.getOrgId());
            task.setPlanId(plan.getId());
            task.setEpisodeId(episode.getId());
            task.setPatientId(episode.getPatientId());
            task.setNodeCode(nodeCode);
            task.setTaskType(node.path("taskType").asText("QUESTIONNAIRE"));
            task.setTitle(node.path("title").asText(nodeCode));
            task.setFormSchemaJsonb(node.toString());
            task.setDueAt(dueAt);
            task.setStatus("PENDING");
            taskMapper.insert(task);
            if (dueAt.isBefore(now)) {
                overdueTransitionService.markOverdue(task, episode, now);
            }
            taskBriefs.add(new PlanDtos.TaskBrief(
                    task.getId(),
                    task.getNodeCode(),
                    task.getTitle(),
                    task.getDueAt(),
                    task.getStatus()
            ));
        }

        auditService.log(actor, "PLAN_CREATE", "PLAN", plan.getId(), Map.of(
                "episodeId", episode.getId(),
                "templateId", template.getId(),
                "taskCount", taskBriefs.size()
        ));

        return new PlanDtos.PlanCreateResponse(
                plan.getId(),
                episode.getId(),
                plan.getName(),
                plan.getStartDate(),
                plan.getEndDate(),
                taskBriefs
        );
    }

    private JsonNode readNodes(String schemaJsonb) {
        try {
            JsonNode root = objectMapper.readTree(schemaJsonb);
            JsonNode nodes = root.get("nodes");
            if (nodes == null || !nodes.isArray()) {
                throw ApiException.badRequest("模板节点格式不正确");
            }
            return nodes;
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw ApiException.badRequest("模板 JSON 无法解析");
        }
    }
}
