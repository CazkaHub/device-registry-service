package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.domain.DeviceRevokeReason;
import jakarta.validation.constraints.NotNull;

public class RevokeDeviceRequest {

    @NotNull(message = "Alasan pencabutan perangkat wajib diisi")
    private DeviceRevokeReason reason;

    public RevokeDeviceRequest() {}

    public RevokeDeviceRequest(DeviceRevokeReason reason) {
        this.reason = reason;
    }

    public DeviceRevokeReason getReason() {
        return reason;
    }

    public void setReason(DeviceRevokeReason reason) {
        this.reason = reason;
    }
}
