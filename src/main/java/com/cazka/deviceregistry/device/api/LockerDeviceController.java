package com.cazka.deviceregistry.device.api;

import com.cazka.deviceregistry.common.response.ApiResponse;
import com.cazka.deviceregistry.config.AwsIotProperties;
import com.cazka.deviceregistry.config.JwtPrincipal;
import com.cazka.deviceregistry.device.api.dto.ActiveDeviceSummaryResponse;
import com.cazka.deviceregistry.device.api.dto.LockerListItemResponse;
import com.cazka.deviceregistry.device.api.dto.OneTimeCredentialsBundleResponse;
import com.cazka.deviceregistry.device.api.dto.ProvisionLockerRequest;
import com.cazka.deviceregistry.device.api.dto.ProvisionLockerResponse;
import com.cazka.deviceregistry.device.api.dto.ReplaceDeviceRequest;
import com.cazka.deviceregistry.device.api.dto.ReplaceDeviceResponse;
import com.cazka.deviceregistry.device.api.dto.RevokeDeviceRequest;
import com.cazka.deviceregistry.device.api.dto.RevokeDeviceResponse;
import com.cazka.deviceregistry.device.api.dto.UpdateLockerLabelRequest;
import com.cazka.deviceregistry.device.api.dto.UpdateLockerResponse;
import com.cazka.deviceregistry.device.application.DeviceProvisionResult;
import com.cazka.deviceregistry.device.application.DeviceReplaceResult;
import com.cazka.deviceregistry.device.application.LockerAndDeviceService;
import com.cazka.deviceregistry.device.domain.ProvisionedIotDevice;
import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class LockerDeviceController {

    private final LockerAndDeviceService lockerAndDeviceService;
    private final AwsIotProperties awsIotProperties;
    private final Clock clock;

    public LockerDeviceController(
            LockerAndDeviceService lockerAndDeviceService,
            AwsIotProperties awsIotProperties,
            Clock clock) {
        this.lockerAndDeviceService = lockerAndDeviceService;
        this.awsIotProperties = awsIotProperties;
        this.clock = clock;
    }

    @GetMapping("/stations/{stationId}/lockers")
    public ResponseEntity<ApiResponse<List<LockerListItemResponse>>> listLockers(
            @PathVariable("stationId") UUID stationId) {
        List<LockerListItemResponse> items =
                lockerAndDeviceService.listLockersByStation(stationId).stream()
                        .map(locker -> {
                            ActiveDeviceSummaryResponse activeDevice =
                                    lockerAndDeviceService
                                            .findActiveDevice(locker.getId())
                                            .map(ActiveDeviceSummaryResponse::fromEntity)
                                            .orElse(null);
                            ActiveDeviceSummaryResponse latestDevice =
                                    activeDevice != null
                                            ? activeDevice
                                            : lockerAndDeviceService
                                                    .findLatestDevice(locker.getId())
                                                    .map(ActiveDeviceSummaryResponse::fromEntity)
                                                    .orElse(null);
                            return LockerListItemResponse.fromEntity(
                                    locker, activeDevice, latestDevice);
                        })
                        .toList();
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "LOCKERS_FETCHED",
                        "Daftar locker berhasil diambil",
                        items,
                        clock.instant()));
    }

    @PostMapping("/stations/{stationId}/lockers")
    public ResponseEntity<ApiResponse<ProvisionLockerResponse>> provisionLocker(
            @PathVariable("stationId") UUID stationId,
            @Valid @RequestBody ProvisionLockerRequest request,
            Authentication authentication) {
        UUID actorId = extractActorId(authentication);
        DeviceProvisionResult result =
                lockerAndDeviceService.provisionLockerAndDevice(
                        stationId, request.getLabel(), actorId);

        ActiveDeviceSummaryResponse deviceSummary =
                ActiveDeviceSummaryResponse.fromEntity(result.getDevice());
        LockerListItemResponse lockerItem =
                LockerListItemResponse.fromEntity(result.getLocker(), deviceSummary);
        OneTimeCredentialsBundleResponse bundle = buildCredentialsBundle(result.getProvisioned());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponse.ok(
                                "LOCKER_PROVISIONED",
                                "Locker dan sertifikat perangkat berhasil dibuat",
                                new ProvisionLockerResponse(lockerItem, deviceSummary, bundle),
                                clock.instant()));
    }

    @PostMapping("/lockers/{lockerId}/replace-device")
    public ResponseEntity<ApiResponse<ReplaceDeviceResponse>> replaceDevice(
            @PathVariable("lockerId") UUID lockerId,
            @Valid @RequestBody ReplaceDeviceRequest request,
            Authentication authentication) {
        UUID actorId = extractActorId(authentication);
        DeviceReplaceResult result =
                lockerAndDeviceService.replaceDevice(lockerId, request.getReason(), actorId);

        ActiveDeviceSummaryResponse newDeviceSummary =
                ActiveDeviceSummaryResponse.fromEntity(result.getNewDevice());
        OneTimeCredentialsBundleResponse bundle = buildCredentialsBundle(result.getProvisioned());

        return ResponseEntity.ok(
                ApiResponse.ok(
                        "DEVICE_REPLACED",
                        "Perangkat locker berhasil diganti",
                        new ReplaceDeviceResponse(
                                result.getLockerId(),
                                result.getRevokedDeviceId(),
                                newDeviceSummary,
                                bundle),
                        clock.instant()));
    }

    @PostMapping("/devices/{deviceId}/revoke")
    public ResponseEntity<ApiResponse<RevokeDeviceResponse>> revokeDevice(
            @PathVariable("deviceId") UUID deviceId,
            @Valid @RequestBody RevokeDeviceRequest request,
            Authentication authentication) {
        UUID actorId = extractActorId(authentication);
        DeviceJpaEntity revoked =
                lockerAndDeviceService.revokeDevice(deviceId, request.getReason(), actorId);
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "DEVICE_REVOKED",
                        "Perangkat berhasil dicabut",
                        RevokeDeviceResponse.fromEntity(revoked),
                        clock.instant()));
    }

    @PatchMapping("/lockers/{lockerId}")
    public ResponseEntity<ApiResponse<UpdateLockerResponse>> updateLockerLabel(
            @PathVariable("lockerId") UUID lockerId,
            @Valid @RequestBody UpdateLockerLabelRequest request,
            Authentication authentication) {
        UUID actorId = extractActorId(authentication);
        LockerJpaEntity updated =
                lockerAndDeviceService.updateLockerLabel(lockerId, request.getLabel(), actorId);
        return ResponseEntity.ok(
                ApiResponse.ok(
                        "LOCKER_UPDATED",
                        "Label locker berhasil diperbarui",
                        UpdateLockerResponse.fromEntity(updated),
                        clock.instant()));
    }

    private OneTimeCredentialsBundleResponse buildCredentialsBundle(
            ProvisionedIotDevice provisioned) {
        String iotEndpoint =
                provisioned.getIotEndpoint() != null && !provisioned.getIotEndpoint().isBlank()
                        ? provisioned.getIotEndpoint()
                        : awsIotProperties.getBrokerEndpoint();
        return new OneTimeCredentialsBundleResponse(
                provisioned.getAwsThingName(),
                iotEndpoint,
                awsIotProperties.getMqttPort(),
                awsIotProperties.getRootCaPem(),
                provisioned.getDeviceCertificatePem(),
                provisioned.getPrivateKeyPem());
    }

    private UUID extractActorId(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof JwtPrincipal principal)) {
            throw new AccessDeniedException("Principal tidak valid");
        }
        return principal.getUserId();
    }
}
