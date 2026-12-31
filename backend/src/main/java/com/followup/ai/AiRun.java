package com.followup.ai;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.followup.common.JsonbStringTypeHandler;
import java.time.Instant;
import lombok.Data;

@Data
@TableName(value = "ai_run", autoResultMap = true)
public class AiRun {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long submissionId;
    private String purpose;
    private String provider;
    private String model;
    private String promptVersion;
    private String inputDigest;
    @TableField(typeHandler = JsonbStringTypeHandler.class)
    private String outputJsonb;
    private Boolean evidenceValid;
    private String status;
    private String errorMessage;
    private Integer latencyMs;
    private Integer promptTokens;
    private Integer completionTokens;
    private Instant createdAt;
}
