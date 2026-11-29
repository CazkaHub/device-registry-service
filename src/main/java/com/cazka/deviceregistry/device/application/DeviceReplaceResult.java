package com.cazka.deviceregistry.device.application;

import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import java.util.UUID;

public class DeviceReplaceResult {

    private final UUID lockerId;
    private final UUID revokedDeviceId;
    private final DeviceJpaEntity newDevice;
    private final ProvisionedIotDevice provisioned;

    public DeviceReplaceResult(
            UUID lockerId,
            UUID revokedDeviceId,
            DeviceJpaEntity newDevice,
            ProvisionedIotDevice provisioned) {
        this.lockerId = lockerId;
        this.revokedDeviceId = revokedDeviceId;
        this.newDevice = newDevice;
        this.provisioned = provisioned;
    }

    public UUID getLockerId() {
        return lockerId;
    }

    public UUID getRevokedDeviceId() {
        return revokedDeviceId;
    }

    public DeviceJpaEntity getNewDevice() {
        return newDevice;
    }

    public ProvisionedIotDevice getProvisioned() {
        return provisioned;
    }
}
