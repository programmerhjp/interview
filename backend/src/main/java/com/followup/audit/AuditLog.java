package com.followup.audit;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.followup.common.JsonbStringTypeHandler;
import java.time.Instant;
import lombok.Data;

@Data
@TableName(value = "audit_log", autoResultMap = true)
public class AuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private String actorType;
    private Long actorId;
    private String action;
    private String entityType;
    private Long entityId;
    @TableField(typeHandler = JsonbStringTypeHandler.class)
    private String detailJsonb;
    private Instant createdAt;
}
