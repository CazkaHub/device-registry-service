package com.cazka.deviceregistry.device.application;

import com.cazka.deviceregistry.audit.application.RegistryAuditService;
import com.cazka.deviceregistry.audit.domain.AuditTargetType;
import com.cazka.deviceregistry.common.exception.AwsIotOperationException;
import com.cazka.deviceregistry.common.exception.ConflictException;
import com.cazka.deviceregistry.common.exception.ResourceNotFoundException;
import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.device.domain.DeviceRevokeReason;
import com.cazka.deviceregistry.device.domain.DeviceStatus;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import com.cazka.deviceregistry.device.infrastructure.SpringDataDeviceRepository;
import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import com.cazka.deviceregistry.locker.infrastructure.SpringDataLockerRepository;
import com.cazka.deviceregistry.station.domain.StationStatus;
import com.cazka.deviceregistry.station.infrastructure.SpringDataStationRepository;
import com.cazka.deviceregistry.station.infrastructure.StationJpaEntity;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LockerAndDeviceService {

    private static final Logger log = LoggerFactory.getLogger(LockerAndDeviceService.class);

    private final SpringDataStationRepository stationRepository;
    private final SpringDataLockerRepository lockerRepository;
    private final SpringDataDeviceRepository deviceRepository;
    private final AwsIotControlPlanePort awsIotControlPlane;
    private final RegistryAuditService auditService;
    private final TransactionTemplate requiresNewTx;
    private final Clock clock;

    public LockerAndDeviceService(
            SpringDataStationRepository stationRepository,
            SpringDataLockerRepository lockerRepository,
            SpringDataDeviceRepository deviceRepository,
            AwsIotControlPlanePort awsIotControlPlane,
            RegistryAuditService auditService,
            PlatformTransactionManager transactionManager,
            Clock clock) {
        this.stationRepository = stationRepository;
        this.lockerRepository = lockerRepository;
        this.deviceRepository = deviceRepository;
        this.awsIotControlPlane = awsIotControlPlane;
        this.auditService = auditService;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<LockerJpaEntity> listLockersByStation(UUID stationId) {
        if (!stationRepository.existsById(stationId)) {
            throw new ResourceNotFoundException("ERR_STATION_NOT_FOUND", "Station tidak ditemukan");
        }
        return lockerRepository.findByStationIdOrderByLabelAsc(stationId);
    }

    @Transactional(readOnly = true)
    public Optional<DeviceJpaEntity> findActiveDevice(UUID lockerId) {
        return deviceRepository.findByLockerIdAndStatus(lockerId, DeviceStatus.ACTIVE);
    }

    @Transactional(readOnly = true)
    public Optional<DeviceJpaEntity> findLatestDevice(UUID lockerId) {
        return deviceRepository.findFirstByLockerIdOrderByActivatedAtDesc(lockerId);
    }

    public DeviceProvisionResult provisionLockerAndDevice(
            UUID stationId, String rawLabel, UUID actorUserId) {
        String label = rawLabel.trim();
        if (!stationRepository.existsById(stationId)) {
            throw new ResourceNotFoundException("ERR_STATION_NOT_FOUND", "Station tidak ditemukan");
        }
        if (lockerRepository.existsByStationIdAndLabel(stationId, label)) {
            throw new ConflictException(
                    "ERR_DUPLICATE_LOCKER_LABEL", "Label locker sudah digunakan pada station ini");
        }

        UUID lockerId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        ProvisionedIotDevice provisioned = awsIotControlPlane.provisionDevice(deviceId);

        try {
            return requiresNewTx.execute(status -> {
                Instant now = clock.instant();
                LockerJpaEntity locker =
                        lockerRepository.saveAndFlush(
                                new LockerJpaEntity(
                                        lockerId,
                                        stationId,
                                        label,
                                        LockerAdminStatus.ACTIVE,
                                        null,
                                        now,
                                        now));
                DeviceJpaEntity device =
                        deviceRepository.saveAndFlush(
                                new DeviceJpaEntity(
                                        deviceId,
                                        lockerId,
                                        DeviceStatus.ACTIVE,
                                        provisioned.getAwsThingName(),
                                        provisioned.getAwsCertificateId(),
                                        provisioned.getAwsCertificateArn(),
                                        provisioned.getAwsIotPolicyName(),
                                        now,
                                        null,
                                        null));

                Map<String, Object> auditData = new LinkedHashMap<>();
                auditData.put("lockerId", lockerId.toString());
                auditData.put("label", label);
                auditData.put("deviceId", deviceId.toString());
                auditData.put("awsThingName", provisioned.getAwsThingName());
                auditService.record(
                        actorUserId,
                        "PROVISION_LOCKER",
                        AuditTargetType.LOCKER,
                        lockerId,
                        null,
                        auditData);

                logSafe("LOCKER_PROVISION", stationId, lockerId, deviceId, "SUCCESS");
                return new DeviceProvisionResult(locker, device, provisioned);
            });
        } catch (DataIntegrityViolationException ex) {
            awsIotControlPlane.cleanupProvisionedDevice(provisioned);
            throw new ConflictException(
                    "ERR_DUPLICATE_LOCKER_LABEL", "Label locker sudah digunakan pada station ini");
        } catch (RuntimeException ex) {
            awsIotControlPlane.cleanupProvisionedDevice(provisioned);
            throw ex;
        }
    }

    public DeviceReplaceResult replaceDevice(
            UUID lockerId, DeviceRevokeReason reason, UUID actorUserId) {
        // Step 1: Lock locker, revoke active device in AWS IoT + commit permanent REVOKED status
        UUID revokedDeviceId =
                requiresNewTx.execute(status -> {
                    LockerJpaEntity locker =
                            lockerRepository
                                    .findByIdForUpdate(lockerId)
                                    .orElseThrow(() ->
                                            new ResourceNotFoundException(
                                                    "ERR_LOCKER_NOT_FOUND",
                                                    "Locker tidak ditemukan"));

                    Optional<DeviceJpaEntity> activeOpt =
                            deviceRepository.findByLockerIdAndStatus(lockerId, DeviceStatus.ACTIVE);
                    if (activeOpt.isEmpty()) {
                        return null;
                    }

                    DeviceJpaEntity oldDevice = activeOpt.get();
                    awsIotControlPlane.revokeCertificate(oldDevice.getAwsCertificateId());

                    Instant now = clock.instant();
                    oldDevice.setStatus(DeviceStatus.REVOKED);
                    oldDevice.setRevokedAt(now);
                    oldDevice.setRevokedReason(reason);
                    deviceRepository.saveAndFlush(oldDevice);

                    locker.setStatus(LockerAdminStatus.OUT_OF_SERVICE);
                    locker.setOutOfServiceReason("Device replacement in progress");
                    locker.setUpdatedAt(now);
                    lockerRepository.saveAndFlush(locker);
                    return oldDevice.getId();
                });

        // Step 2: Provision new device in AWS IoT Core (if this fails, old cert remains REVOKED)
        UUID newDeviceId = UUID.randomUUID();
        ProvisionedIotDevice provisioned;
        try {
            provisioned = awsIotControlPlane.provisionDevice(newDeviceId);
        } catch (AwsIotOperationException ex) {
            throw new AwsIotOperationException(
                    "ERR_AWS_IOT_SYNC_FAILED",
                    "Perangkat lama sudah dicabut tetapi gagal membuat perangkat baru di AWS IoT Core");
        }

        // Step 3: Persist new ACTIVE device + audit
        try {
            DeviceJpaEntity savedNewDevice =
                    requiresNewTx.execute(status -> {
                        Instant now = clock.instant();
                        DeviceJpaEntity newDevice =
                                deviceRepository.saveAndFlush(
                                        new DeviceJpaEntity(
                                                newDeviceId,
                                                lockerId,
                                                DeviceStatus.ACTIVE,
                                                provisioned.getAwsThingName(),
                                                provisioned.getAwsCertificateId(),
                                                provisioned.getAwsCertificateArn(),
                                                provisioned.getAwsIotPolicyName(),
                                                now,
                                                null,
                                                null));

                        Map<String, Object> oldVal = new LinkedHashMap<>();
                        oldVal.put(
                                "revokedDeviceId",
                                revokedDeviceId != null ? revokedDeviceId.toString() : null);
                        oldVal.put("reason", reason.name());

                        Map<String, Object> newVal = new LinkedHashMap<>();
                        newVal.put("newDeviceId", newDeviceId.toString());
                        newVal.put("awsThingName", provisioned.getAwsThingName());

                        auditService.record(
                                actorUserId,
                                "REPLACE_DEVICE",
                                AuditTargetType.DEVICE,
                                newDeviceId,
                                oldVal,
                                newVal);

                        logSafe("DEVICE_REPLACE", null, lockerId, newDeviceId, "SUCCESS");
                        return newDevice;
                    });
            return new DeviceReplaceResult(lockerId, revokedDeviceId, savedNewDevice, provisioned);
        } catch (RuntimeException ex) {
            awsIotControlPlane.cleanupProvisionedDevice(provisioned);
            throw ex;
        }
    }

    @Transactional
    public DeviceJpaEntity revokeDevice(
            UUID deviceId, DeviceRevokeReason reason, UUID actorUserId) {
        DeviceJpaEntity device =
                deviceRepository
                        .findByIdForUpdate(deviceId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ERR_DEVICE_NOT_FOUND", "Perangkat tidak ditemukan"));

        if (device.getStatus() == DeviceStatus.REVOKED) {
            throw new ConflictException(
                    "ERR_DEVICE_ALREADY_REVOKED", "Perangkat sudah dicabut sebelumnya");
        }

        awsIotControlPlane.revokeCertificate(device.getAwsCertificateId());

        Instant now = clock.instant();
        device.setStatus(DeviceStatus.REVOKED);
        device.setRevokedAt(now);
        device.setRevokedReason(reason);
        DeviceJpaEntity saved = deviceRepository.saveAndFlush(device);

        lockerRepository
                .findByIdForUpdate(device.getLockerId())
                .ifPresent(locker -> {
                    if (locker.getStatus() != LockerAdminStatus.OUT_OF_SERVICE) {
                        locker.setStatus(LockerAdminStatus.OUT_OF_SERVICE);
                        locker.setOutOfServiceReason("Device revoked: " + reason.name());
                        locker.setUpdatedAt(now);
                        lockerRepository.saveAndFlush(locker);
                    }
                });

        Map<String, Object> oldVal = Map.of("status", DeviceStatus.ACTIVE.name());
        Map<String, Object> newVal =
                Map.of("status", DeviceStatus.REVOKED.name(), "revokedReason", reason.name());
        auditService.record(
                actorUserId, "REVOKE_DEVICE", AuditTargetType.DEVICE, deviceId, oldVal, newVal);

        logSafe("DEVICE_REVOKE", null, device.getLockerId(), deviceId, "SUCCESS");
        return saved;
    }

    @Transactional
    public LockerJpaEntity updateLockerLabel(UUID lockerId, String rawLabel, UUID actorUserId) {
        LockerJpaEntity locker =
                lockerRepository
                        .findByIdForUpdate(lockerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ERR_LOCKER_NOT_FOUND", "Locker tidak ditemukan"));

        String newLabel = rawLabel.trim();
        if (lockerRepository.existsByStationIdAndLabelAndIdNot(
                locker.getStationId(), newLabel, lockerId)) {
            throw new ConflictException(
                    "ERR_DUPLICATE_LOCKER_LABEL", "Label locker sudah digunakan pada station ini");
        }

        String oldLabel = locker.getLabel();
        locker.setLabel(newLabel);
        locker.setUpdatedAt(clock.instant());
        LockerJpaEntity saved = lockerRepository.saveAndFlush(locker);

        auditService.record(
                actorUserId,
                "UPDATE_LOCKER",
                AuditTargetType.LOCKER,
                lockerId,
                Map.of("label", oldLabel),
                Map.of("label", newLabel));

        return saved;
    }

    @Transactional
    public LockerJpaEntity updateLockerServiceStatus(
            UUID lockerId, LockerAdminStatus newStatus, String reason, UUID actorUserId) {
        LockerJpaEntity locker =
                lockerRepository
                        .findByIdForUpdate(lockerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ERR_LOCKER_NOT_FOUND", "Locker tidak ditemukan"));

        LockerAdminStatus oldStatus = locker.getStatus();
        locker.setStatus(newStatus);
        locker.setOutOfServiceReason(newStatus == LockerAdminStatus.OUT_OF_SERVICE ? reason : null);
        locker.setUpdatedAt(clock.instant());
        LockerJpaEntity saved = lockerRepository.saveAndFlush(locker);

        String action = newStatus == LockerAdminStatus.OUT_OF_SERVICE ? "SET_OOS" : "SET_ACTIVE";
        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("status", newStatus.name());
        if (reason != null && newStatus == LockerAdminStatus.OUT_OF_SERVICE) {
            newVal.put("reason", reason);
        }

        auditService.record(
                actorUserId,
                action,
                AuditTargetType.LOCKER,
                lockerId,
                Map.of("status", oldStatus.name()),
                newVal);
        return saved;
    }

    @Transactional(readOnly = true)
    public DeviceContextResult resolveDeviceContext(UUID deviceId) {
        DeviceJpaEntity device =
                deviceRepository
                        .findById(deviceId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ERR_UNKNOWN_DEVICE",
                                        "Perangkat tidak dikenal pada registry"));

        LockerJpaEntity locker =
                lockerRepository
                        .findById(device.getLockerId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ERR_LOCKER_NOT_FOUND", "Locker tidak ditemukan"));

        StationJpaEntity station =
                stationRepository
                        .findById(locker.getStationId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "ERR_STATION_NOT_FOUND", "Station tidak ditemukan"));

        boolean allowed = true;
        String rejectionCode = null;
        if (device.getStatus() == DeviceStatus.REVOKED) {
            allowed = false;
            rejectionCode = "REJECTED_DEVICE_REVOKED";
        } else if (locker.getStatus() == LockerAdminStatus.OUT_OF_SERVICE) {
            allowed = false;
            rejectionCode = "REJECTED_LOCKER_OOS";
        } else if (station.getStatus() == StationStatus.INACTIVE) {
            allowed = false;
            rejectionCode = "REJECTED_STATION_INACTIVE";
        }

        return new DeviceContextResult(
                device.getId(),
                device.getStatus(),
                locker.getId(),
                locker.getLabel(),
                locker.getStatus(),
                station.getId(),
                station.getName(),
                station.getStatus(),
                allowed,
                rejectionCode);
    }

    private void logSafe(
            String operation, UUID stationId, UUID lockerId, UUID deviceId, String outcome) {
        MDC.put("operation", operation);
        MDC.put("outcome", outcome);
        if (stationId != null) {
            MDC.put("stationId", stationId.toString());
        }
        if (lockerId != null) {
            MDC.put("lockerId", lockerId.toString());
        }
        if (deviceId != null) {
            MDC.put("deviceId", deviceId.toString());
        }
        try {
            log.info("Registry operation completed");
        } finally {
            MDC.remove("operation");
            MDC.remove("outcome");
            MDC.remove("stationId");
            MDC.remove("lockerId");
            MDC.remove("deviceId");
        }
    }
}
