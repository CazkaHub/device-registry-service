package com.cazka.deviceregistry.audit.api;

import com.cazka.deviceregistry.audit.application.RegistryAuditService;
import com.cazka.deviceregistry.audit.domain.AuditTargetType;
import com.cazka.deviceregistry.audit.infrastructure.RegistryAuditLogJpaEntity;
import com.cazka.deviceregistry.common.response.ApiResponse;
import com.cazka.deviceregistry.common.response.PageMeta;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/registry")
public class RegistryAuditController {

    private final RegistryAuditService auditService;
    private final Clock clock;

    public RegistryAuditController(RegistryAuditService auditService, Clock clock) {
        this.auditService = auditService;
        this.clock = clock;
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<List<AuditLogItemResponse>>> listAuditLogs(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "targetType", required = false) String targetType) {
        Page<RegistryAuditLogJpaEntity> result =
                auditService.listAuditLogs(page, limit, targetType);
        List<AuditLogItemResponse> items =
                result.getContent().stream()
                        .map(a ->
                                new AuditLogItemResponse(
                                        a.getId(),
                                        a.getActorUserId(),
                                        a.getAction(),
                                        a.getTargetType(),
                                        a.getTargetId(),
                                        a.getOldValue(),
                                        a.getNewValue(),
                                        a.getCreatedAt()))
                        .toList();
        PageMeta meta =
                new PageMeta(
                        result.getNumber() + 1,
                        result.getSize(),
                        result.getTotalElements(),
                        result.getTotalPages());
        return ResponseEntity.ok(
                ApiResponse.okPaged(
                        "SUCCESS",
                        "Riwayat audit registry berhasil diambil",
                        items,
                        meta,
                        clock.instant()));
    }

    public static class AuditLogItemResponse {

        private final UUID id;
        private final UUID actorUserId;
        private final String action;
        private final AuditTargetType targetType;
        private final UUID targetId;
        private final String oldValue;
        private final String newValue;
        private final Instant createdAt;

        public AuditLogItemResponse(
                UUID id,
                UUID actorUserId,
                String action,
                AuditTargetType targetType,
                UUID targetId,
                String oldValue,
                String newValue,
                Instant createdAt) {
            this.id = id;
            this.actorUserId = actorUserId;
            this.action = action;
            this.targetType = targetType;
            this.targetId = targetId;
            this.oldValue = oldValue;
            this.newValue = newValue;
            this.createdAt = createdAt;
        }

        public UUID getId() {
            return id;
        }

        public UUID getActorUserId() {
            return actorUserId;
        }

        public String getAction() {
            return action;
        }

        public AuditTargetType getTargetType() {
            return targetType;
        }

        public UUID getTargetId() {
            return targetId;
        }

        public String getOldValue() {
            return oldValue;
        }

        public String getNewValue() {
            return newValue;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }
    }
}
