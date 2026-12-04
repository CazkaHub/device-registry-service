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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/registry")
public class RegistryAuditController {

    @Autowired private RegistryAuditService auditService;
    @Autowired private Clock clock;

    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<List<AuditLogItemResponse>>> listAuditLogs(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "targetType", required = false) String targetType) {
        Page<RegistryAuditLogJpaEntity> result =
                auditService.listAuditLogs(page, limit, targetType);
        List<AuditLogItemResponse> items =
                result.getContent().stream().map(AuditLogItemResponse::fromEntity).toList();

        return ResponseEntity.ok(
                ApiResponse.okPaged(
                        "SUCCESS",
                        "Riwayat audit registry berhasil diambil",
                        items,
                        PageMeta.from(result),
                        clock.instant()));
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class AuditLogItemResponse {

        private final UUID id;
        private final UUID actorUserId;
        private final String action;
        private final AuditTargetType targetType;
        private final UUID targetId;
        private final String oldValue;
        private final String newValue;
        private final Instant createdAt;

        public static AuditLogItemResponse fromEntity(RegistryAuditLogJpaEntity entity) {
            return AuditLogItemResponse.builder()
                    .id(entity.getId())
                    .actorUserId(entity.getActorUserId())
                    .action(entity.getAction())
                    .targetType(entity.getTargetType())
                    .targetId(entity.getTargetId())
                    .oldValue(entity.getOldValue())
                    .newValue(entity.getNewValue())
                    .createdAt(entity.getCreatedAt())
                    .build();
        }
    }
}
