package com.followup.task;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.followup.common.JsonbStringTypeHandler;
import java.time.Instant;
import lombok.Data;

@Data
@TableName(value = "followup_task", autoResultMap = true)
public class FollowupTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long planId;
    private Long episodeId;
    private Long patientId;
    private String nodeCode;
    private String taskType;
    private String title;
    @TableField(typeHandler = JsonbStringTypeHandler.class)
    private String formSchemaJsonb;
    private Instant dueAt;
    private String status;
    private Instant completedAt;
    private Instant createdAt;
    private Instant updatedAt;
}
