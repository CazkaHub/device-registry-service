package com.cazka.deviceregistry.device.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProvisionLockerResponse {

    private LockerListItemResponse locker;
    private ActiveDeviceSummaryResponse device;
    private OneTimeCredentialsBundleResponse oneTimeCredentialsBundle;
}
