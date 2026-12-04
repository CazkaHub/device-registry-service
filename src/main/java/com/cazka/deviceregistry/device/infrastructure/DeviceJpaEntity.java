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
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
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
}
