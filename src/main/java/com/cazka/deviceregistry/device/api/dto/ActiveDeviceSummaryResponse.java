package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import java.time.Instant;
import java.util.UUID;

public class ActiveDeviceSummaryResponse {

    private UUID deviceId;
    private String awsThingName;
    private String awsCertificateId;
    private String status;
    private Instant activatedAt;

    public ActiveDeviceSummaryResponse() {}

    public ActiveDeviceSummaryResponse(
            UUID deviceId,
            String awsThingName,
            String awsCertificateId,
            String status,
            Instant activatedAt) {
        this.deviceId = deviceId;
        this.awsThingName = awsThingName;
        this.awsCertificateId = awsCertificateId;
        this.status = status;
        this.activatedAt = activatedAt;
    }

    public static ActiveDeviceSummaryResponse fromEntity(DeviceJpaEntity entity) {
        return new ActiveDeviceSummaryResponse(
                entity.getId(),
                entity.getAwsThingName(),
                entity.getAwsCertificateId(),
                entity.getStatus().name(),
                entity.getActivatedAt());
    }

    public UUID getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(UUID deviceId) {
        this.deviceId = deviceId;
    }

    public String getAwsThingName() {
        return awsThingName;
    }

    public void setAwsThingName(String awsThingName) {
        this.awsThingName = awsThingName;
    }

    public String getAwsCertificateId() {
        return awsCertificateId;
    }

    public void setAwsCertificateId(String awsCertificateId) {
        this.awsCertificateId = awsCertificateId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }

    public void setActivatedAt(Instant activatedAt) {
        this.activatedAt = activatedAt;
    }
}
