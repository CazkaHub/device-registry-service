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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StationService {

    private static final Logger log = LoggerFactory.getLogger(StationService.class);

    private final SpringDataStationRepository stationRepository;
    private final SpringDataLockerRepository lockerRepository;
    private final RegistryAuditService auditService;
    private final RegistryProperties registryProperties;
    private final Clock clock;

    public StationService(
            SpringDataStationRepository stationRepository,
            SpringDataLockerRepository lockerRepository,
            RegistryAuditService auditService,
            RegistryProperties registryProperties,
            Clock clock) {
        this.stationRepository = stationRepository;
        this.lockerRepository = lockerRepository;
        this.auditService = auditService;
        this.registryProperties = registryProperties;
        this.clock = clock;
    }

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
            StationStatus status;
            try {
                status = StationStatus.valueOf(statusParam.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new InvalidRequestException(
                        "ERR_INVALID_QUERY_PARAM",
                        "Parameter status station hanya mendukung ACTIVE atau INACTIVE");
            }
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
                new StationJpaEntity(
                        UUID.randomUUID(),
                        name.trim(),
                        address.trim(),
                        StationStatus.ACTIVE,
                        resolvedTz,
                        now,
                        now);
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

        MDC.put("operation", "STATION_CREATE");
        MDC.put("stationId", saved.getId().toString());
        MDC.put("outcome", "SUCCESS");
        try {
            log.info("Station created");
        } finally {
            MDC.remove("operation");
            MDC.remove("stationId");
            MDC.remove("outcome");
        }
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
            try {
                station.setStatus(StationStatus.valueOf(statusParam.trim().toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw new InvalidRequestException(
                        "ERR_VALIDATION_FAILED", "Status station harus ACTIVE atau INACTIVE");
            }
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

        MDC.put("operation", "STATION_UPDATE");
        MDC.put("stationId", saved.getId().toString());
        MDC.put("outcome", "SUCCESS");
        try {
            log.info("Station updated");
        } finally {
            MDC.remove("operation");
            MDC.remove("stationId");
            MDC.remove("outcome");
        }
        return saved;
    }

    private void validateTimezone(String timezone) {
        try {
            ZoneId.of(timezone);
        } catch (Exception ex) {
            throw new InvalidRequestException(
                    "ERR_VALIDATION_FAILED", "Timezone station tidak valid");
        }
    }
}
