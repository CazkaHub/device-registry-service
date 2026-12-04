package com.cazka.deviceregistry.device.application;

import com.cazka.deviceregistry.device.domain.DeviceStatus;
import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import com.cazka.deviceregistry.station.domain.StationStatus;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class DeviceContextResult {

    private final UUID deviceId;
    private final DeviceStatus deviceStatus;
    private final UUID lockerId;
    private final String lockerLabel;
    private final LockerAdminStatus lockerStatus;
    private final UUID stationId;
    private final String stationName;
    private final StationStatus stationStatus;
    private final boolean allowedToTransact;
    private final String rejectionCode;
}
