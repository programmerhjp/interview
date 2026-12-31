package com.followup.task;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.followup.common.JsonbStringTypeHandler;
import java.time.Instant;
import lombok.Data;

@Data
@TableName(value = "questionnaire_submission", autoResultMap = true)
public class QuestionnaireSubmission {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long taskId;
    private Long episodeId;
    private Long patientId;
    @TableField(typeHandler = JsonbStringTypeHandler.class)
    private String answersJsonb;
    private String freeText;
    private String rulePriority;
    @TableField(typeHandler = JsonbStringTypeHandler.class)
    private String ruleHitsJsonb;
    private Boolean needsFollowup;
    private String aiStatus;
    private String idempotencyKey;
    private Instant submittedAt;
}
