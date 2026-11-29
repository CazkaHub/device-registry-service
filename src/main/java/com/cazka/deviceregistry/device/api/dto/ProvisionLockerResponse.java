package com.cazka.deviceregistry.device.api.dto;

public class ProvisionLockerResponse {

    private LockerListItemResponse locker;
    private ActiveDeviceSummaryResponse device;
    private OneTimeCredentialsBundleResponse oneTimeCredentialsBundle;

    public ProvisionLockerResponse() {}

    public ProvisionLockerResponse(
            LockerListItemResponse locker,
            ActiveDeviceSummaryResponse device,
            OneTimeCredentialsBundleResponse oneTimeCredentialsBundle) {
        this.locker = locker;
        this.device = device;
        this.oneTimeCredentialsBundle = oneTimeCredentialsBundle;
    }

    public LockerListItemResponse getLocker() {
        return locker;
    }

    public void setLocker(LockerListItemResponse locker) {
        this.locker = locker;
    }

    public ActiveDeviceSummaryResponse getDevice() {
        return device;
    }

    public void setDevice(ActiveDeviceSummaryResponse device) {
        this.device = device;
    }

    public OneTimeCredentialsBundleResponse getOneTimeCredentialsBundle() {
        return oneTimeCredentialsBundle;
    }

    public void setOneTimeCredentialsBundle(
            OneTimeCredentialsBundleResponse oneTimeCredentialsBundle) {
        this.oneTimeCredentialsBundle = oneTimeCredentialsBundle;
    }
}
