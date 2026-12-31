package com.followup.patient;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Data;

@Data
@TableName("patient")
public class Patient {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private String patientNo;
    private String name;
    private String gender;
    private LocalDate birthDate;
    private String phoneMasked;
    private String phoneEncrypted;
    private String phoneBlindIndex;
    private Instant createdAt;
    private Instant updatedAt;
}
