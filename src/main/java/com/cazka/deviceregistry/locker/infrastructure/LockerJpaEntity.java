package com.cazka.deviceregistry.locker.infrastructure;

import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lockers")
public class LockerJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "station_id", nullable = false, updatable = false)
    private UUID stationId;

    @Column(name = "label", nullable = false, length = 50)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private LockerAdminStatus status;

    @Column(name = "out_of_service_reason")
    private String outOfServiceReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected LockerJpaEntity() {}

    public LockerJpaEntity(
            UUID id,
            UUID stationId,
            String label,
            LockerAdminStatus status,
            String outOfServiceReason,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.stationId = stationId;
        this.label = label;
        this.status = status;
        this.outOfServiceReason = outOfServiceReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getStationId() {
        return stationId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public LockerAdminStatus getStatus() {
        return status;
    }

    public void setStatus(LockerAdminStatus status) {
        this.status = status;
    }

    public String getOutOfServiceReason() {
        return outOfServiceReason;
    }

    public void setOutOfServiceReason(String outOfServiceReason) {
        this.outOfServiceReason = outOfServiceReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
