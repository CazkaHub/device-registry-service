package com.cazka.deviceregistry.device.infrastructure;

import com.cazka.deviceregistry.device.domain.DeviceRevokeReason;
import com.cazka.deviceregistry.device.domain.DeviceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "devices")
public class DeviceJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "locker_id", nullable = false, updatable = false)
    private UUID lockerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DeviceStatus status;

    @Column(
            name = "aws_thing_name",
            nullable = false,
            unique = true,
            updatable = false,
            length = 128)
    private String awsThingName;

    @Column(
            name = "aws_certificate_id",
            nullable = false,
            unique = true,
            updatable = false,
            length = 128)
    private String awsCertificateId;

    @Column(name = "aws_certificate_arn", nullable = false, unique = true, updatable = false)
    private String awsCertificateArn;

    @Column(name = "aws_iot_policy_name", nullable = false, updatable = false, length = 128)
    private String awsIotPolicyName;

    @Column(name = "activated_at", nullable = false, updatable = false)
    private Instant activatedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "revoked_reason", length = 50)
    private DeviceRevokeReason revokedReason;

    protected DeviceJpaEntity() {}

    public DeviceJpaEntity(
            UUID id,
            UUID lockerId,
            DeviceStatus status,
            String awsThingName,
            String awsCertificateId,
            String awsCertificateArn,
            String awsIotPolicyName,
            Instant activatedAt,
            Instant revokedAt,
            DeviceRevokeReason revokedReason) {
        this.id = id;
        this.lockerId = lockerId;
        this.status = status;
        this.awsThingName = awsThingName;
        this.awsCertificateId = awsCertificateId;
        this.awsCertificateArn = awsCertificateArn;
        this.awsIotPolicyName = awsIotPolicyName;
        this.activatedAt = activatedAt;
        this.revokedAt = revokedAt;
        this.revokedReason = revokedReason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getLockerId() {
        return lockerId;
    }

    public DeviceStatus getStatus() {
        return status;
    }

    public void setStatus(DeviceStatus status) {
        this.status = status;
    }

    public String getAwsThingName() {
        return awsThingName;
    }

    public String getAwsCertificateId() {
        return awsCertificateId;
    }

    public String getAwsCertificateArn() {
        return awsCertificateArn;
    }

    public String getAwsIotPolicyName() {
        return awsIotPolicyName;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public DeviceRevokeReason getRevokedReason() {
        return revokedReason;
    }

    public void setRevokedReason(DeviceRevokeReason revokedReason) {
        this.revokedReason = revokedReason;
    }
}
