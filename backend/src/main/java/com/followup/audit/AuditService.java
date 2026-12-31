package com.followup.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.followup.iam.ActorPrincipal;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogMapper auditLogMapper, ObjectMapper objectMapper) {
        this.auditLogMapper = auditLogMapper;
        this.objectMapper = objectMapper;
    }

    public void log(
            ActorPrincipal actor,
            String action,
            String entityType,
            Long entityId,
            Object detail
    ) {
        AuditLog log = new AuditLog();
        log.setActorType(actor == null ? "SYSTEM" : actor.getActorType());
        log.setActorId(actor == null ? null : (actor.isStaff() ? actor.getUserId() : actor.getPatientId()));
        log.setOrgId(actor == null ? 1L : actor.getOrgId());
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetailJsonb(toJson(detail));
        auditLogMapper.insert(log);
    }

    public void logSystem(String action, String entityType, Long entityId, Object detail) {
        log(null, action, entityType, entityId, detail);
    }

    private String toJson(Object detail) {
        if (detail == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException exception) {
            return "{\"message\":\"audit_detail_serialization_failed\"}";
        }
    }
}
