package com.followup.patient;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Data;

@Data
@TableName("care_episode")
public class CareEpisode {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long deptId;
    private String deptName;
    private Long patientId;
    private String episodeNo;
    private String diagnosisTag;
    private LocalDate dischargeDate;
    private Long primaryNurseId;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}
