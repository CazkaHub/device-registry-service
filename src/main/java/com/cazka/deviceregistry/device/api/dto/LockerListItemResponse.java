package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LockerListItemResponse {

    private UUID lockerId;
    private String label;
    private String status;
    private String outOfServiceReason;
    private ActiveDeviceSummaryResponse activeDevice;
    private ActiveDeviceSummaryResponse latestDevice;
    private Instant createdAt;

    public LockerListItemResponse(
            UUID lockerId,
            String label,
            String status,
            String outOfServiceReason,
            ActiveDeviceSummaryResponse activeDevice) {
        this(lockerId, label, status, outOfServiceReason, activeDevice, activeDevice, null);
    }

    public static LockerListItemResponse fromEntity(
            LockerJpaEntity locker, ActiveDeviceSummaryResponse activeDevice) {
        return fromEntity(locker, activeDevice, activeDevice);
    }

    public static LockerListItemResponse fromEntity(
            LockerJpaEntity locker,
            ActiveDeviceSummaryResponse activeDevice,
            ActiveDeviceSummaryResponse latestDevice) {
        return LockerListItemResponse.builder()
                .lockerId(locker.getId())
                .label(locker.getLabel())
                .status(locker.getStatus().name())
                .outOfServiceReason(locker.getOutOfServiceReason())
                .activeDevice(activeDevice)
                .latestDevice(latestDevice)
                .createdAt(locker.getCreatedAt())
                .build();
    }
}
