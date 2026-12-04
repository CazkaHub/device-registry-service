package com.cazka.deviceregistry.station.application;

import com.cazka.deviceregistry.audit.application.RegistryAuditService;
import com.cazka.deviceregistry.audit.domain.AuditTargetType;
import com.cazka.deviceregistry.common.exception.InvalidRequestException;
import com.cazka.deviceregistry.common.exception.ResourceNotFoundException;
import com.cazka.deviceregistry.config.RegistryProperties;
import com.cazka.deviceregistry.locker.infrastructure.SpringDataLockerRepository;
import com.cazka.deviceregistry.station.domain.StationStatus;
import com.cazka.deviceregistry.station.infrastructure.SpringDataStationRepository;
import com.cazka.deviceregistry.station.infrastructure.StationJpaEntity;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class StationService {

    @Autowired private SpringDataStationRepository stationRepository;
    @Autowired private SpringDataLockerRepository lockerRepository;
    @Autowired private RegistryAuditService auditService;
    @Autowired private RegistryProperties registryProperties;
    @Autowired private Clock clock;

    @Transactional(readOnly = true)
    public Page<StationJpaEntity> listStations(Integer page, Integer limit, String statusParam) {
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
        if (statusParam != null && !statusParam.isBlank()) {
            StationStatus status =
                    parseStatus(
                            statusParam,
                            "ERR_INVALID_QUERY_PARAM",
                            "Parameter status station hanya mendukung ACTIVE atau INACTIVE");
            return stationRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        }
        return stationRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    @Transactional(readOnly = true)
    public long countLockers(UUID stationId) {
        return lockerRepository.countByStationId(stationId);
    }

    @Transactional
    public StationJpaEntity createStation(
            String name, String address, String timezone, UUID actorUserId) {
        String resolvedTz =
                (timezone == null || timezone.isBlank()) ? "Asia/Jakarta" : timezone.trim();
        validateTimezone(resolvedTz);

        Instant now = clock.instant();
        StationJpaEntity entity =
                StationJpaEntity.builder()
                        .id(UUID.randomUUID())
                        .name(name.trim())
                        .address(address.trim())
                        .status(StationStatus.ACTIVE)
                        .timezone(resolvedTz)
                        .createdAt(now)
                        .updatedAt(now)
                        .build();
        StationJpaEntity saved = stationRepository.saveAndFlush(entity);

        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("name", saved.getName());
        newVal.put("address", saved.getAddress());
        newVal.put("status", saved.getStatus().name());
        newVal.put("timezone", saved.getTimezone());
        auditService.record(
                actorUserId,
                "CREATE_STATION",
                AuditTargetType.STATION,
                saved.getId(),
                null,
                newVal);

        logStationEvent("STATION_CREATE", saved.getId(), "Station created");
        return saved;
    }

    @Transactional
    public StationJpaEntity updateStation(
            UUID stationId, String name, String address, String statusParam, UUID actorUserId) {
        StationJpaEntity station =
                stationRepository
                        .findById(stationId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ERR_STATION_NOT_FOUND", "Station tidak ditemukan"));

        Map<String, Object> oldVal = new LinkedHashMap<>();
        oldVal.put("name", station.getName());
        oldVal.put("address", station.getAddress());
        oldVal.put("status", station.getStatus().name());

        if (name != null && !name.isBlank()) {
            station.setName(name.trim());
        }
        if (address != null && !address.isBlank()) {
            station.setAddress(address.trim());
        }
        if (statusParam != null && !statusParam.isBlank()) {
            station.setStatus(
                    parseStatus(
                            statusParam,
                            "ERR_VALIDATION_FAILED",
                            "Status station harus ACTIVE atau INACTIVE"));
        }
        station.setUpdatedAt(clock.instant());
        StationJpaEntity saved = stationRepository.saveAndFlush(station);

        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("name", saved.getName());
        newVal.put("address", saved.getAddress());
        newVal.put("status", saved.getStatus().name());
        auditService.record(
                actorUserId,
                "UPDATE_STATION",
                AuditTargetType.STATION,
                saved.getId(),
                oldVal,
                newVal);

        logStationEvent("STATION_UPDATE", saved.getId(), "Station updated");
        return saved;
    }

    private StationStatus parseStatus(String rawStatus, String errorCode, String errorMessage) {
        try {
            return StationStatus.valueOf(rawStatus.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidRequestException(errorCode, errorMessage);
        }
    }

    private void validateTimezone(String timezone) {
        try {
            ZoneId.of(timezone);
        } catch (Exception ex) {
            throw new InvalidRequestException(
                    "ERR_VALIDATION_FAILED", "Timezone station tidak valid");
        }
    }

    private void logStationEvent(String operation, UUID stationId, String message) {
        MDC.put("operation", operation);
        MDC.put("stationId", stationId.toString());
        MDC.put("outcome", "SUCCESS");
        try {
            log.info(message);
        } finally {
            MDC.remove("operation");
            MDC.remove("stationId");
            MDC.remove("outcome");
        }
    }
}
