package com.cazka.deviceregistry.device.application;

import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class DeviceProvisionResult {

    private final LockerJpaEntity locker;
    private final DeviceJpaEntity device;
    private final ProvisionedIotDevice provisioned;
}
