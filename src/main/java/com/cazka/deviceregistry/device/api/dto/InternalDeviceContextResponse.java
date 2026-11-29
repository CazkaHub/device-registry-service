package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.domain.DeviceStatus;
import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import com.cazka.deviceregistry.station.domain.StationStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public class InternalDeviceContextResponse {

    private final UUID deviceId;
    private final DeviceStatus deviceStatus;
    private final UUID lockerId;
    private final String lockerLabel;
    private final LockerAdminStatus lockerStatus;
    private final UUID stationId;
    private final String stationName;
    private final StationStatus stationStatus;
    private final boolean isAllowedToTransact;
    private final String rejectionCode;

    public InternalDeviceContextResponse(
            UUID deviceId,
            DeviceStatus deviceStatus,
            UUID lockerId,
            String lockerLabel,
            LockerAdminStatus lockerStatus,
            UUID stationId,
            String stationName,
            StationStatus stationStatus,
            boolean isAllowedToTransact,
            String rejectionCode) {
        this.deviceId = deviceId;
        this.deviceStatus = deviceStatus;
        this.lockerId = lockerId;
        this.lockerLabel = lockerLabel;
        this.lockerStatus = lockerStatus;
        this.stationId = stationId;
        this.stationName = stationName;
        this.stationStatus = stationStatus;
        this.isAllowedToTransact = isAllowedToTransact;
        this.rejectionCode = rejectionCode;
    }

    public UUID getDeviceId() {
        return deviceId;
    }

    public DeviceStatus getDeviceStatus() {
        return deviceStatus;
    }

    public UUID getLockerId() {
        return lockerId;
    }

    public String getLockerLabel() {
        return lockerLabel;
    }

    public LockerAdminStatus getLockerStatus() {
        return lockerStatus;
    }

    public UUID getStationId() {
        return stationId;
    }

    public String getStationName() {
        return stationName;
    }

    public StationStatus getStationStatus() {
        return stationStatus;
    }

    @JsonProperty("isAllowedToTransact")
    public boolean isAllowedToTransact() {
        return isAllowedToTransact;
    }

    public String getRejectionCode() {
        return rejectionCode;
    }
}
