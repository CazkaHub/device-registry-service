package com.cazka.deviceregistry.device.infrastructure;

import com.cazka.deviceregistry.device.domain.DeviceStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataDeviceRepository extends JpaRepository<DeviceJpaEntity, UUID> {

    Optional<DeviceJpaEntity> findByLockerIdAndStatus(UUID lockerId, DeviceStatus status);

    Optional<DeviceJpaEntity> findFirstByLockerIdOrderByActivatedAtDesc(UUID lockerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DeviceJpaEntity d WHERE d.id = :id")
    Optional<DeviceJpaEntity> findByIdForUpdate(@Param("id") UUID id);
}
