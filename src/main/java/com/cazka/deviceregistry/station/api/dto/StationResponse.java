package com.cazka.deviceregistry.station.api.dto;

import com.cazka.deviceregistry.station.domain.StationStatus;
import com.cazka.deviceregistry.station.infrastructure.StationJpaEntity;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StationResponse {

    private final UUID id;
    private final String name;
    private final String address;
    private final StationStatus status;
    private final String timezone;
    private final Long totalLockers;
    private final Instant createdAt;
    private final Instant updatedAt;

    public static StationResponse fromEntity(StationJpaEntity entity, Long totalLockers) {
        return StationResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .address(entity.getAddress())
                .status(entity.getStatus())
                .timezone(entity.getTimezone())
                .totalLockers(totalLockers)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
