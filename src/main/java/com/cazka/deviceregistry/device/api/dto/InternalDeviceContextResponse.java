package com.cazka.deviceregistry.device.api.dto;

import com.cazka.deviceregistry.device.application.DeviceContextResult;
import com.cazka.deviceregistry.device.domain.DeviceStatus;
import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import com.cazka.deviceregistry.station.domain.StationStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class InternalDeviceContextResponse {

    private final UUID deviceId;
    private final DeviceStatus deviceStatus;
    private final UUID lockerId;
    private final String lockerLabel;
    private final LockerAdminStatus lockerStatus;
    private final UUID stationId;
    private final String stationName;
    private final StationStatus stationStatus;

    @JsonProperty("isAllowedToTransact")
    private final boolean isAllowedToTransact;

    private final String rejectionCode;

    public static InternalDeviceContextResponse fromResult(DeviceContextResult ctx) {
        return InternalDeviceContextResponse.builder()
                .deviceId(ctx.getDeviceId())
                .deviceStatus(ctx.getDeviceStatus())
                .lockerId(ctx.getLockerId())
                .lockerLabel(ctx.getLockerLabel())
                .lockerStatus(ctx.getLockerStatus())
                .stationId(ctx.getStationId())
                .stationName(ctx.getStationName())
                .stationStatus(ctx.getStationStatus())
                .isAllowedToTransact(ctx.isAllowedToTransact())
                .rejectionCode(ctx.getRejectionCode())
                .build();
    }
}
