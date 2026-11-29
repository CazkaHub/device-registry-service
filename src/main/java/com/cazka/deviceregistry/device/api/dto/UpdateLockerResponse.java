package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import java.time.Instant;
import java.util.UUID;

public class UpdateLockerResponse {

    private UUID lockerId;
    private String label;
    private Instant updatedAt;

    public UpdateLockerResponse() {}

    public UpdateLockerResponse(UUID lockerId, String label, Instant updatedAt) {
        this.lockerId = lockerId;
        this.label = label;
        this.updatedAt = updatedAt;
    }

    public static UpdateLockerResponse fromEntity(LockerJpaEntity entity) {
        return new UpdateLockerResponse(entity.getId(), entity.getLabel(), entity.getUpdatedAt());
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
