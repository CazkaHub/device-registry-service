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
public class ActiveDeviceSummaryResponse {

    private UUID deviceId;
    private String awsThingName;
    private String awsCertificateId;
    private String status;
    private Instant activatedAt;

    public static ActiveDeviceSummaryResponse fromEntity(DeviceJpaEntity entity) {
        return ActiveDeviceSummaryResponse.builder()
                .deviceId(entity.getId())
                .awsThingName(entity.getAwsThingName())
                .awsCertificateId(entity.getAwsCertificateId())
                .status(entity.getStatus().name())
                .activatedAt(entity.getActivatedAt())
                .build();
    }
}
