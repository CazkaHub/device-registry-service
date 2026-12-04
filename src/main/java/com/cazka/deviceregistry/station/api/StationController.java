package com.cazka.deviceregistry.station.api;

import com.cazka.deviceregistry.common.response.ApiResponse;
import com.cazka.deviceregistry.common.response.PageMeta;
import com.cazka.deviceregistry.config.JwtPrincipal;
import com.cazka.deviceregistry.station.api.dto.CreateStationRequest;
import com.cazka.deviceregistry.station.api.dto.StationResponse;
import com.cazka.deviceregistry.station.api.dto.UpdateStationRequest;
import com.cazka.deviceregistry.station.application.StationService;
import com.cazka.deviceregistry.station.infrastructure.StationJpaEntity;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stations")
public class StationController {

    @Autowired private StationService stationService;
    @Autowired private Clock clock;

    @GetMapping
    public ResponseEntity<ApiResponse<List<StationResponse>>> listStations(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "status", required = false) String status) {
        Page<StationJpaEntity> result = stationService.listStations(page, limit, status);
        List<StationResponse> items =
                result.getContent().stream()
                        .map(s ->
                                StationResponse.fromEntity(
                                        s, stationService.countLockers(s.getId())))
                        .toList();

        return ResponseEntity.ok(
                ApiResponse.okPaged(
                        "SUCCESS",
                        "Daftar station berhasil diambil",
                        items,
                        PageMeta.from(result),
                        clock.instant()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<StationResponse>> createStation(
            @Valid @RequestBody CreateStationRequest request, Authentication authentication) {
        UUID actorId = JwtPrincipal.extractUserId(authentication);
        StationJpaEntity created =
                stationService.createStation(
                        request.getName(), request.getAddress(), request.getTimezone(), actorId);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        ApiResponse.ok(
                                "STATION_CREATED",
                                "Station baru berhasil dibuat",
                                StationResponse.fromEntity(created, 0L),
                                clock.instant()));
    }

    @PatchMapping("/{stationId}")
    public ResponseEntity<ApiResponse<StationResponse>> updateStation(
            @PathVariable("stationId") UUID stationId,
            @Valid @RequestBody UpdateStationRequest request,
            Authentication authentication) {
        UUID actorId = JwtPrincipal.extractUserId(authentication);
        StationJpaEntity updated =
                stationService.updateStation(
                        stationId,
                        request.getName(),
                        request.getAddress(),
                        request.getStatus(),
                        actorId);

        return ResponseEntity.ok(
                ApiResponse.ok(
                        "STATION_UPDATED",
                        "Station berhasil diperbarui",
                        StationResponse.fromEntity(updated, null),
                        clock.instant()));
    }
}
