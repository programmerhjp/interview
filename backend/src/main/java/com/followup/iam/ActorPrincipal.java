package com.followup.iam;

import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ActorPrincipal implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String actorType;
    private final Long userId;
    private final Long patientId;
    private final String username;
    private final String displayName;
    private final String role;
    private final Long orgId;
    private final Long deptId;

    public boolean isStaff() {
        return "STAFF".equals(actorType);
    }

    public boolean isPatient() {
        return "PATIENT".equals(actorType);
    }

    public boolean isAdminOrHead() {
        return "ADMIN".equals(role) || "HEAD_NURSE".equals(role);
    }

    public Long staffId() {
        return isStaff() ? userId : null;
    }

    public Long getStaffId() {
        return staffId();
    }
}
