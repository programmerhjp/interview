package com.followup.clinicalcase;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.followup.common.JsonbStringTypeHandler;
import java.time.Instant;
import lombok.Data;

@Data
@TableName(value = "followup_case", autoResultMap = true)
public class FollowupCase {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long deptId;
    private Long episodeId;
    private Long patientId;
    private Long sourceTaskId;
    private Long sourceSubmissionId;
    private String triggerSource;
    private String title;
    private String priority;
    private String status;
    private Long assigneeId;
    private String aiReviewStatus;
    private String aiRejectReason;
    @TableField(typeHandler = JsonbStringTypeHandler.class)
    private String aiResultJsonb;
    private Instant nextFollowUpAt;
    private Instant openedAt;
    private Instant closedAt;
    private Instant updatedAt;
}
