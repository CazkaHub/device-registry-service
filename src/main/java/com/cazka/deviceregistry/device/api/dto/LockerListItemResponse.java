package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import java.time.Instant;
import java.util.UUID;

public class LockerListItemResponse {

    private UUID lockerId;
    private String label;
    private String status;
    private String outOfServiceReason;
    private ActiveDeviceSummaryResponse activeDevice;
    private ActiveDeviceSummaryResponse latestDevice;
    private Instant createdAt;

    public LockerListItemResponse() {}

    public LockerListItemResponse(
            UUID lockerId,
            String label,
            String status,
            String outOfServiceReason,
            ActiveDeviceSummaryResponse activeDevice) {
        this(lockerId, label, status, outOfServiceReason, activeDevice, activeDevice, null);
    }

    public LockerListItemResponse(
            UUID lockerId,
            String label,
            String status,
            String outOfServiceReason,
            ActiveDeviceSummaryResponse activeDevice,
            ActiveDeviceSummaryResponse latestDevice,
            Instant createdAt) {
        this.lockerId = lockerId;
        this.label = label;
        this.status = status;
        this.outOfServiceReason = outOfServiceReason;
        this.activeDevice = activeDevice;
        this.latestDevice = latestDevice;
        this.createdAt = createdAt;
    }

    public static LockerListItemResponse fromEntity(
            LockerJpaEntity locker, ActiveDeviceSummaryResponse activeDevice) {
        return fromEntity(locker, activeDevice, activeDevice);
    }

    public static LockerListItemResponse fromEntity(
            LockerJpaEntity locker,
            ActiveDeviceSummaryResponse activeDevice,
            ActiveDeviceSummaryResponse latestDevice) {
        return new LockerListItemResponse(
                locker.getId(),
                locker.getLabel(),
                locker.getStatus().name(),
                locker.getOutOfServiceReason(),
                activeDevice,
                latestDevice,
                locker.getCreatedAt());
    }

    public UUID getLockerId() {
        return lockerId;
    }

    public void setLockerId(UUID lockerId) {
        this.lockerId = lockerId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getOutOfServiceReason() {
        return outOfServiceReason;
    }

    public void setOutOfServiceReason(String outOfServiceReason) {
        this.outOfServiceReason = outOfServiceReason;
    }

    public ActiveDeviceSummaryResponse getActiveDevice() {
        return activeDevice;
    }

    public void setActiveDevice(ActiveDeviceSummaryResponse activeDevice) {
        this.activeDevice = activeDevice;
    }

    public ActiveDeviceSummaryResponse getLatestDevice() {
        return latestDevice;
    }

    public void setLatestDevice(ActiveDeviceSummaryResponse latestDevice) {
        this.latestDevice = latestDevice;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
