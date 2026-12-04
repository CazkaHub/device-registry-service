package com.cazka.deviceregistry.device.api;

import com.cazka.deviceregistry.device.api.dto.InternalDeviceContextResponse;
import com.cazka.deviceregistry.device.api.dto.UpdateLockerServiceStatusRequest;
import com.cazka.deviceregistry.device.application.DeviceContextResult;
import com.cazka.deviceregistry.device.application.LockerAndDeviceService;
import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1")
public class InternalRegistryController {

    @Autowired private LockerAndDeviceService lockerAndDeviceService;

    @GetMapping("/devices/{deviceId}/context")
    public ResponseEntity<InternalDeviceContextResponse> resolveDeviceContext(
            @PathVariable("deviceId") UUID deviceId) {
        DeviceContextResult ctx = lockerAndDeviceService.resolveDeviceContext(deviceId);
        return ResponseEntity.ok(InternalDeviceContextResponse.fromResult(ctx));
    }

    @GetMapping("/lockers/{lockerId}/active-device")
    public ResponseEntity<InternalLockerActiveDeviceResponse> resolveLockerActiveDevice(
            @PathVariable("lockerId") UUID lockerId) {
        return lockerAndDeviceService
                .findActiveDevice(lockerId)
                .map(device ->
                        ResponseEntity.ok(
                                new InternalLockerActiveDeviceResponse(
                                        lockerId, device.getId(), device.getStatus().name())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PatchMapping("/lockers/{lockerId}/service-status")
    public ResponseEntity<InternalLockerStatusResponse> updateLockerServiceStatus(
            @PathVariable("lockerId") UUID lockerId,
            @Valid @RequestBody UpdateLockerServiceStatusRequest request) {
        LockerJpaEntity updated =
                lockerAndDeviceService.updateLockerServiceStatus(
                        lockerId,
                        request.getStatus(),
                        request.getReason(),
                        request.getActorUserId());
        return ResponseEntity.ok(
                new InternalLockerStatusResponse(
                        updated.getId(),
                        updated.getStatus(),
                        updated.getOutOfServiceReason(),
                        updated.getUpdatedAt()));
    }

    @Getter
    @AllArgsConstructor
    public static class InternalLockerStatusResponse {

        private final UUID lockerId;
        private final LockerAdminStatus status;
        private final String outOfServiceReason;
        private final Instant updatedAt;
    }

    @Getter
    @AllArgsConstructor
    public static class InternalLockerActiveDeviceResponse {

        private final UUID lockerId;
        private final UUID deviceId;
        private final String deviceStatus;
    }
}
