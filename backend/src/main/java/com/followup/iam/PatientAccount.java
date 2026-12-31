package com.followup.iam;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

@Data
@TableName("patient_account")
public class PatientAccount {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long patientId;
    private String authType;
    private String identifier;
    private String passwordHash;
    private String relation;
    private Boolean enabled;
    private Instant lastLoginAt;
    private Instant createdAt;
    private Instant updatedAt;
}
