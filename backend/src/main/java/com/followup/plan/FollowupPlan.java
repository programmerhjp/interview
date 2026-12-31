package com.followup.plan;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Data;

@Data
@TableName("followup_plan")
public class FollowupPlan {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long episodeId;
    private Long patientId;
    private Long templateId;
    private Integer templateVersion;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private Long createdBy;
    private Instant createdAt;
    private Instant updatedAt;
}
