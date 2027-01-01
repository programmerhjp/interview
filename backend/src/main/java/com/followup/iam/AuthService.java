package com.followup.iam;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.followup.common.ApiException;
import com.followup.patient.Patient;
import com.followup.patient.PatientMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final StaffUserMapper staffUserMapper;
    private final PatientAccountMapper patientAccountMapper;
    private final PatientMapper patientMapper;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository securityContextRepository;
    private final boolean roleSwitchEnabled;
    private final boolean demoEnabled;

    public AuthService(
            StaffUserMapper staffUserMapper,
            PatientAccountMapper patientAccountMapper,
            PatientMapper patientMapper,
            PasswordEncoder passwordEncoder,
            SecurityContextRepository securityContextRepository,
            Environment environment,
            @Value("${app.demo.role-switch-enabled:false}") boolean roleSwitchEnabled
    ) {
        this.staffUserMapper = staffUserMapper;
        this.patientAccountMapper = patientAccountMapper;
        this.patientMapper = patientMapper;
        this.passwordEncoder = passwordEncoder;
        this.securityContextRepository = securityContextRepository;
        this.roleSwitchEnabled = roleSwitchEnabled;
        this.demoEnabled = environment.acceptsProfiles(Profiles.of("demo"));
    }

    public AuthDtos.AuthMeResponse loginStaff(
            AuthDtos.LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        StaffUser staff = staffUserMapper.selectOne(Wrappers.<StaffUser>lambdaQuery()
                .eq(StaffUser::getUsername, request.username())
                .eq(StaffUser::getEnabled, true)
                .last("LIMIT 1"));
        if (staff == null || staff.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), staff.getPasswordHash())) {
            throw ApiException.unauthorized("用户名或密码错误");
        }
        ActorPrincipal principal = fromStaff(staff);
        establishSession(principal, staffAuthorities(staff.getRole()), httpRequest, httpResponse);
        return toMe(principal);
    }

    public AuthDtos.AuthMeResponse loginPatient(
            AuthDtos.LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        PatientAccount account = findPasswordAccount(request.username());
        if (account == null || account.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw ApiException.unauthorized("用户名或密码错误");
        }
        Patient patient = patientMapper.selectById(account.getPatientId());
        if (patient == null) {
            throw ApiException.unauthorized("患者账号异常");
        }
        ActorPrincipal principal = fromPatient(account, patient);
        establishSession(principal, List.of(new SimpleGrantedAuthority("ROLE_PATIENT")), httpRequest, httpResponse);
        return toMe(principal);
    }

    public AuthDtos.AuthMeResponse switchRole(
            AuthDtos.DemoSwitchRoleRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String actorType = request.actorType().trim().toUpperCase();
        if ("STAFF".equals(actorType)) {
            StaffUser staff = staffUserMapper.selectOne(Wrappers.<StaffUser>lambdaQuery()
                    .eq(StaffUser::getUsername, request.targetUsername())
                    .eq(StaffUser::getEnabled, true)
                    .last("LIMIT 1"));
            if (staff == null) {
                throw ApiException.notFound("预置医护账号不存在");
            }
            ActorPrincipal principal = fromStaff(staff);
            establishSession(principal, staffAuthorities(staff.getRole()), httpRequest, httpResponse);
            return toMe(principal);
        }
        if ("PATIENT".equals(actorType)) {
            PatientAccount account = findPasswordAccount(request.targetUsername());
            if (account == null) {
                throw ApiException.notFound("预置患者账号不存在");
            }
            Patient patient = patientMapper.selectById(account.getPatientId());
            if (patient == null) {
                throw ApiException.notFound("预置患者不存在");
            }
            ActorPrincipal principal = fromPatient(account, patient);
            establishSession(principal, List.of(new SimpleGrantedAuthority("ROLE_PATIENT")), httpRequest, httpResponse);
            return toMe(principal);
        }
        throw ApiException.badRequest("actorType 只支持 STAFF / PATIENT");
    }

    public void logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        ResponseCookie cookie = ResponseCookie.from("FOLLOWUP_SESSION", "")
                .path("/")
                .maxAge(0)
                .httpOnly(true)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public AuthDtos.AuthMeResponse toMe(ActorPrincipal principal) {
        return new AuthDtos.AuthMeResponse(
                principal.getActorType(),
                principal.getUserId(),
                principal.getPatientId(),
                principal.getUsername(),
                principal.getDisplayName(),
                principal.getRole(),
                principal.getOrgId(),
                demoEnabled,
                roleSwitchEnabled
        );
    }

    private PatientAccount findPasswordAccount(String identifier) {
        return patientAccountMapper.selectOne(Wrappers.<PatientAccount>lambdaQuery()
                .eq(PatientAccount::getAuthType, "PASSWORD")
                .eq(PatientAccount::getIdentifier, identifier)
                .eq(PatientAccount::getEnabled, true)
                .last("LIMIT 1"));
    }

    private ActorPrincipal fromStaff(StaffUser staff) {
        return new ActorPrincipal(
                "STAFF",
                staff.getId(),
                null,
                staff.getUsername(),
                staff.getDisplayName(),
                staff.getRole(),
                staff.getOrgId(),
                staff.getDeptId()
        );
    }

    private ActorPrincipal fromPatient(PatientAccount account, Patient patient) {
        return new ActorPrincipal(
                "PATIENT",
                account.getId(),
                patient.getId(),
                account.getIdentifier(),
                patient.getName(),
                "PATIENT",
                patient.getOrgId(),
                null
        );
    }

    private List<GrantedAuthority> staffAuthorities(String role) {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private void establishSession(
            ActorPrincipal principal,
            List<GrantedAuthority> authorities,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
