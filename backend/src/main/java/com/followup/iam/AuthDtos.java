package com.followup.iam;

import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "username 不能为空") String username,
            @NotBlank(message = "password 不能为空") String password
    ) {
    }

    public record AuthMeResponse(
            String actorType,
            Long userId,
            Long patientId,
            String username,
            String displayName,
            String role,
            Long orgId,
            boolean demoEnabled,
            boolean roleSwitchEnabled
    ) {
    }

    public record SessionResponse(
            boolean authenticated,
            AuthMeResponse user
    ) {
    }

    public record DemoSwitchRoleRequest(
            @NotBlank(message = "targetUsername 不能为空") String targetUsername,
            @NotBlank(message = "actorType 不能为空") String actorType
    ) {
    }
}
