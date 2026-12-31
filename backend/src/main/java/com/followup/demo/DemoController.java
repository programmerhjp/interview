package com.followup.demo;

import com.followup.audit.AuditService;
import com.followup.common.ApiException;
import com.followup.common.ApiResponse;
import com.followup.iam.AuthDtos;
import com.followup.iam.AuthService;
import com.followup.iam.ActorPrincipal;
import com.followup.iam.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/demo")
@Profile("demo")
public class DemoController {

    private final DemoSeedService demoSeedService;
    private final AuthService authService;
    private final AuditService auditService;
    private final boolean roleSwitchEnabled;

    public DemoController(
            DemoSeedService demoSeedService,
            AuthService authService,
            AuditService auditService,
            @Value("${app.demo.role-switch-enabled:false}") boolean roleSwitchEnabled
    ) {
        this.demoSeedService = demoSeedService;
        this.authService = authService;
        this.auditService = auditService;
        this.roleSwitchEnabled = roleSwitchEnabled;
    }

    @PostMapping("/switch-role")
    public ApiResponse<AuthDtos.AuthMeResponse> switchRole(
            @Valid @RequestBody AuthDtos.DemoSwitchRoleRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        if (!roleSwitchEnabled) {
            throw ApiException.notFound("演示角色切换未启用");
        }
        return ApiResponse.ok(authService.switchRole(request, httpRequest, httpResponse));
    }

    @PostMapping("/reset")
    public ApiResponse<Map<String, Object>> reset() {
        ActorPrincipal actor = CurrentUser.require();
        if (!actor.isStaff()) {
            throw ApiException.forbidden("仅医护人员可重置演示数据");
        }
        demoSeedService.reset();
        auditService.log(actor, "DEMO_RESET", "DEMO", null, Map.of("patients", 10));
        return ApiResponse.ok(Map.of("reset", true, "patients", 10));
    }
}
