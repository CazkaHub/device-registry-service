package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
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
public class RevokeDeviceResponse {

    private UUID deviceId;
    private String status;
    private String revokedReason;
    private Instant revokedAt;

    public static RevokeDeviceResponse fromEntity(DeviceJpaEntity entity) {
        return RevokeDeviceResponse.builder()
                .deviceId(entity.getId())
                .status(entity.getStatus().name())
                .revokedReason(
                        entity.getRevokedReason() != null ? entity.getRevokedReason().name() : null)
                .revokedAt(entity.getRevokedAt())
                .build();
    }
}
