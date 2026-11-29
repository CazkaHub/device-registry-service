package com.cazka.deviceregistry.station.api.dto;

import com.cazka.deviceregistry.station.domain.StationStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class StationResponse {

    private final UUID id;
    private final String name;
    private final String address;
    private final StationStatus status;
    private final String timezone;
    private final Long totalLockers;
    private final Instant createdAt;
    private final Instant updatedAt;

    public StationResponse(
            UUID id,
            String name,
            String address,
            StationStatus status,
            String timezone,
            Long totalLockers,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.status = status;
        this.timezone = timezone;
        this.totalLockers = totalLockers;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public StationStatus getStatus() {
        return status;
    }

    public String getTimezone() {
        return timezone;
    }

    public Long getTotalLockers() {
        return totalLockers;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
