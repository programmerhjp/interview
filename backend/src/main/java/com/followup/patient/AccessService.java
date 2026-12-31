package com.followup.patient;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.followup.clinicalcase.FollowupCase;
import com.followup.common.ApiException;
import com.followup.iam.ActorPrincipal;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

@Service
public class AccessService {

    private final CareEpisodeMapper careEpisodeMapper;

    public AccessService(CareEpisodeMapper careEpisodeMapper) {
        this.careEpisodeMapper = careEpisodeMapper;
    }

    public List<CareEpisode> accessibleEpisodes(ActorPrincipal actor) {
        requireStaff(actor);
        var query = Wrappers.<CareEpisode>lambdaQuery()
                .eq(CareEpisode::getOrgId, actor.getOrgId())
                .orderByDesc(CareEpisode::getId);
        if (!actor.isAdminOrHead()) {
            query.eq(CareEpisode::getPrimaryNurseId, actor.getStaffId());
        }
        return careEpisodeMapper.selectList(query);
    }

    public CareEpisode requireEpisodeAccess(ActorPrincipal actor, Long episodeId) {
        requireStaff(actor);
        CareEpisode episode = careEpisodeMapper.selectById(episodeId);
        if (episode == null) {
            throw ApiException.notFound("就诊周期不存在");
        }
        if (!canAccessEpisode(actor, episode)) {
            throw ApiException.forbidden("无权访问该患者");
        }
        return episode;
    }

    public boolean canAccessEpisode(ActorPrincipal actor, CareEpisode episode) {
        if (actor == null || episode == null || !actor.isStaff()) {
            return false;
        }
        if (!Objects.equals(actor.getOrgId(), episode.getOrgId())) {
            return false;
        }
        if (actor.isAdminOrHead()) {
            return true;
        }
        return Objects.equals(actor.getStaffId(), episode.getPrimaryNurseId());
    }

    public void requireCaseAccess(ActorPrincipal actor, FollowupCase followupCase, CareEpisode episode) {
        requireStaff(actor);
        if (followupCase == null || episode == null) {
            throw ApiException.notFound("异常事项不存在");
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

    private void requireStaff(ActorPrincipal actor) {
        if (actor == null || !actor.isStaff()) {
            throw ApiException.forbidden("仅医护人员可访问");
        }
    }
}
