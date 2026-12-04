package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLockerResponse {

    private UUID lockerId;
    private String label;
    private Instant updatedAt;

    public static UpdateLockerResponse fromEntity(LockerJpaEntity entity) {
        return new UpdateLockerResponse(entity.getId(), entity.getLabel(), entity.getUpdatedAt());
    }
}
