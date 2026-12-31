package com.followup.template;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.followup.common.JsonbStringTypeHandler;
import java.time.Instant;
import lombok.Data;

@Data
@TableName(value = "template", autoResultMap = true)
public class FollowupTemplate {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private String code;
    private String name;
    private Integer version;
    @TableField(typeHandler = JsonbStringTypeHandler.class)
    private String schemaJsonb;
    private Boolean active;
    private Instant createdAt;
}
