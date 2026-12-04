package com.cazka.deviceregistry.device.application;

import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class DeviceReplaceResult {

    private final UUID lockerId;
    private final UUID revokedDeviceId;
    private final DeviceJpaEntity newDevice;
    private final ProvisionedIotDevice provisioned;
}
