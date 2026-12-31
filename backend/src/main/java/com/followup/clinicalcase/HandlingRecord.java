package com.followup.clinicalcase;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

@Data
@TableName("handling_record")
public class HandlingRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long caseId;
    private String action;
    private String resultNote;
    private Instant nextFollowUpAt;
    private Long createdBy;
    private Instant createdAt;
}
