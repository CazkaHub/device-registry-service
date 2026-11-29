package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import java.util.UUID;

public class LockerListItemResponse {

    private UUID lockerId;
    private String label;
    private String status;
    private String outOfServiceReason;
    private ActiveDeviceSummaryResponse activeDevice;

    public LockerListItemResponse() {}

    public LockerListItemResponse(
            UUID lockerId,
            String label,
            String status,
            String outOfServiceReason,
            ActiveDeviceSummaryResponse activeDevice) {
        this.lockerId = lockerId;
        this.label = label;
        this.status = status;
        this.outOfServiceReason = outOfServiceReason;
        this.activeDevice = activeDevice;
    }

    public static LockerListItemResponse fromEntity(
            LockerJpaEntity locker, ActiveDeviceSummaryResponse activeDevice) {
        return new LockerListItemResponse(
                locker.getId(),
                locker.getLabel(),
                locker.getStatus().name(),
                locker.getOutOfServiceReason(),
                activeDevice);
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
}
