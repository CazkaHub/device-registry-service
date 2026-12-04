package com.cazka.deviceregistry.device.api.dto;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReplaceDeviceResponse {

    private UUID lockerId;
    private UUID revokedDeviceId;
    private ActiveDeviceSummaryResponse newDevice;
    private OneTimeCredentialsBundleResponse oneTimeCredentialsBundle;
}
