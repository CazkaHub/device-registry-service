package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLockerServiceStatusRequest {

    @NotNull(message = "status wajib diisi")
    private LockerAdminStatus status;

    private String reason;

    @NotNull(message = "actorUserId wajib diisi")
    private UUID actorUserId;
}
