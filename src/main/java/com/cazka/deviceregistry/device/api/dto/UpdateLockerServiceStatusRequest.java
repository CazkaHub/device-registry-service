package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public class UpdateLockerServiceStatusRequest {

    @NotNull(message = "status wajib diisi")
    private LockerAdminStatus status;

    private String reason;

    @NotNull(message = "actorUserId wajib diisi")
    private UUID actorUserId;

    public UpdateLockerServiceStatusRequest() {}

    public LockerAdminStatus getStatus() {
        return status;
    }

    public void setStatus(LockerAdminStatus status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public void setActorUserId(UUID actorUserId) {
        this.actorUserId = actorUserId;
    }
}
