package com.cazka.deviceregistry.device.application;

import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;

public class DeviceProvisionResult {

    private final LockerJpaEntity locker;
    private final DeviceJpaEntity device;
    private final ProvisionedIotDevice provisioned;

    public DeviceProvisionResult(
            LockerJpaEntity locker, DeviceJpaEntity device, ProvisionedIotDevice provisioned) {
        this.locker = locker;
        this.device = device;
        this.provisioned = provisioned;
    }

    public LockerJpaEntity getLocker() {
        return locker;
    }

    public DeviceJpaEntity getDevice() {
        return device;
    }

    public ProvisionedIotDevice getProvisioned() {
        return provisioned;
    }
}
