package com.followup.iam;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;
import lombok.Data;

@Data
@TableName("staff_user")
public class StaffUser {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orgId;
    private Long deptId;
    private String username;
    private String passwordHash;
    private String displayName;
    private String role;
    private Boolean enabled;
    private Instant lastLoginAt;
    private Instant createdAt;
    private Instant updatedAt;
}
