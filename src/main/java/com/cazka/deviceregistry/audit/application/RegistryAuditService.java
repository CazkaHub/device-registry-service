package com.cazka.deviceregistry.audit.application;

import com.cazka.deviceregistry.audit.domain.AuditTargetType;
import com.cazka.deviceregistry.audit.infrastructure.RegistryAuditLogJpaEntity;
import com.cazka.deviceregistry.audit.infrastructure.SpringDataRegistryAuditLogRepository;
import com.cazka.deviceregistry.common.exception.InvalidRequestException;
import com.cazka.deviceregistry.config.RegistryProperties;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class RegistryAuditService {

    @Autowired private SpringDataRegistryAuditLogRepository auditRepository;
    @Autowired private RegistryProperties registryProperties;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private Clock clock;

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
                RegistryAuditLogJpaEntity.builder()
                        .id(UUID.randomUUID())
                        .actorUserId(actorUserId)
                        .action(action)
                        .targetType(targetType)
                        .targetId(targetId)
                        .oldValue(oldJson)
                        .newValue(newJson)
                        .createdAt(clock.instant())
                        .build();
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
            AuditTargetType targetType = parseTargetType(targetTypeParam);
            return auditRepository.findByTargetTypeOrderByCreatedAtDesc(targetType, pageable);
        }
        return auditRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    private AuditTargetType parseTargetType(String targetTypeParam) {
        try {
            return AuditTargetType.valueOf(targetTypeParam.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidRequestException(
                    "ERR_INVALID_QUERY_PARAM",
                    "targetType hanya mendukung STATION, LOCKER, atau DEVICE");
        }
    }
}
