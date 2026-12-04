package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.domain.DeviceRevokeReason;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RevokeDeviceRequest {

    @NotNull(message = "Alasan pencabutan perangkat wajib diisi")
    private DeviceRevokeReason reason;
}
