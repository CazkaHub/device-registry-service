package com.cazka.deviceregistry.audit.application;

import com.cazka.deviceregistry.audit.domain.AuditTargetType;
import com.cazka.deviceregistry.audit.infrastructure.RegistryAuditLogJpaEntity;
import com.cazka.deviceregistry.audit.infrastructure.SpringDataRegistryAuditLogRepository;
import com.cazka.deviceregistry.common.exception.InvalidRequestException;
import com.cazka.deviceregistry.config.RegistryProperties;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class RegistryAuditService {

    private final SpringDataRegistryAuditLogRepository auditRepository;
    private final RegistryProperties registryProperties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public RegistryAuditService(
            SpringDataRegistryAuditLogRepository auditRepository,
            RegistryProperties registryProperties,
            ObjectMapper objectMapper,
            Clock clock) {
        this.auditRepository = auditRepository;
        this.registryProperties = registryProperties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void record(
            UUID actorUserId,
            String action,
            AuditTargetType targetType,
            UUID targetId,
            Map<String, Object> oldValue,
            Map<String, Object> newValue) {
        String oldJson = oldValue == null ? null : objectMapper.writeValueAsString(oldValue);
        String newJson = newValue == null ? null : objectMapper.writeValueAsString(newValue);
        RegistryAuditLogJpaEntity entity =
                new RegistryAuditLogJpaEntity(
                        UUID.randomUUID(),
                        actorUserId,
                        action,
                        targetType,
                        targetId,
                        oldJson,
                        newJson,
                        clock.instant());
        auditRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public Page<RegistryAuditLogJpaEntity> listAuditLogs(
            Integer page, Integer limit, String targetTypeParam) {
        int resolvedPage = page != null ? page : 1;
        int resolvedLimit =
                limit != null ? limit : registryProperties.getRegistry().getDefaultPageSize();
        int maxPageSize = registryProperties.getRegistry().getMaxPageSize();

        if (resolvedPage < 1 || resolvedLimit < 1 || resolvedLimit > maxPageSize) {
            throw new InvalidRequestException(
                    "ERR_INVALID_PAGINATION",
                    "Parameter page minimal 1 dan limit antara 1 sampai " + maxPageSize);
        }

        PageRequest pageable = PageRequest.of(resolvedPage - 1, resolvedLimit);
        if (targetTypeParam != null && !targetTypeParam.isBlank()) {
            AuditTargetType targetType;
            try {
                targetType = AuditTargetType.valueOf(targetTypeParam.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new InvalidRequestException(
                        "ERR_INVALID_QUERY_PARAM",
                        "targetType hanya mendukung STATION, LOCKER, atau DEVICE");
            }
            return auditRepository.findByTargetTypeOrderByCreatedAtDesc(targetType, pageable);
        }
        return auditRepository.findAllByOrderByCreatedAtDesc(pageable);
    }
}
