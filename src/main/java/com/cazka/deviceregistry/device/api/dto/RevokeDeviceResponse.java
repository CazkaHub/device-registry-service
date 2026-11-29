package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import java.time.Instant;
import java.util.UUID;

public class RevokeDeviceResponse {

    private UUID deviceId;
    private String status;
    private String revokedReason;
    private Instant revokedAt;

    public RevokeDeviceResponse() {}

    public RevokeDeviceResponse(
            UUID deviceId, String status, String revokedReason, Instant revokedAt) {
        this.deviceId = deviceId;
        this.status = status;
        this.revokedReason = revokedReason;
        this.revokedAt = revokedAt;
    }

    public static RevokeDeviceResponse fromEntity(DeviceJpaEntity entity) {
        return new RevokeDeviceResponse(
                entity.getId(),
                entity.getStatus().name(),
                entity.getRevokedReason() != null ? entity.getRevokedReason().name() : null,
                entity.getRevokedAt());
    }

    public UUID getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(UUID deviceId) {
        this.deviceId = deviceId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRevokedReason() {
        return revokedReason;
    }

    public void setRevokedReason(String revokedReason) {
        this.revokedReason = revokedReason;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }
}
