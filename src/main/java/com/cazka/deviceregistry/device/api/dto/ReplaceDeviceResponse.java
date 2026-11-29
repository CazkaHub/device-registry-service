package com.cazka.deviceregistry.device.api.dto;

import java.util.UUID;

public class ReplaceDeviceResponse {

    private UUID lockerId;
    private UUID revokedDeviceId;
    private ActiveDeviceSummaryResponse newDevice;
    private OneTimeCredentialsBundleResponse oneTimeCredentialsBundle;

    public ReplaceDeviceResponse() {}

    public ReplaceDeviceResponse(
            UUID lockerId,
            UUID revokedDeviceId,
            ActiveDeviceSummaryResponse newDevice,
            OneTimeCredentialsBundleResponse oneTimeCredentialsBundle) {
        this.lockerId = lockerId;
        this.revokedDeviceId = revokedDeviceId;
        this.newDevice = newDevice;
        this.oneTimeCredentialsBundle = oneTimeCredentialsBundle;
    }

    public UUID getLockerId() {
        return lockerId;
    }

    public void setLockerId(UUID lockerId) {
        this.lockerId = lockerId;
    }

    public UUID getRevokedDeviceId() {
        return revokedDeviceId;
    }

    public void setRevokedDeviceId(UUID revokedDeviceId) {
        this.revokedDeviceId = revokedDeviceId;
    }

    public ActiveDeviceSummaryResponse getNewDevice() {
        return newDevice;
    }

    public void setNewDevice(ActiveDeviceSummaryResponse newDevice) {
        this.newDevice = newDevice;
    }

    public OneTimeCredentialsBundleResponse getOneTimeCredentialsBundle() {
        return oneTimeCredentialsBundle;
    }

    public void setOneTimeCredentialsBundle(
            OneTimeCredentialsBundleResponse oneTimeCredentialsBundle) {
        this.oneTimeCredentialsBundle = oneTimeCredentialsBundle;
    }
}
