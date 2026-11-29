package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.domain.DeviceRevokeReason;
import jakarta.validation.constraints.NotNull;

public class ReplaceDeviceRequest {

    @NotNull(message = "Alasan penggantian perangkat wajib diisi")
    private DeviceRevokeReason reason;

    public ReplaceDeviceRequest() {}

    public ReplaceDeviceRequest(DeviceRevokeReason reason) {
        this.reason = reason;
    }

    public DeviceRevokeReason getReason() {
        return reason;
    }

    public void setReason(DeviceRevokeReason reason) {
        this.reason = reason;
    }
}
