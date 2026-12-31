package com.followup.task;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Data;

@Data
@TableName("patient_observation")
public class PatientObservation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long patientId;
    private Long episodeId;
    private Long submissionId;
    private String metricCode;
    private BigDecimal valueNum;
    private String unit;
    private Instant measuredAt;
}
