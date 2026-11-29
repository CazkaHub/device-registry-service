package com.cazka.deviceregistry.locker.infrastructure;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataLockerRepository extends JpaRepository<LockerJpaEntity, UUID> {

    List<LockerJpaEntity> findByStationIdOrderByLabelAsc(UUID stationId);

    long countByStationId(UUID stationId);

    boolean existsByStationIdAndLabel(UUID stationId, String label);

    boolean existsByStationIdAndLabelAndIdNot(UUID stationId, String label, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM LockerJpaEntity l WHERE l.id = :id")
    Optional<LockerJpaEntity> findByIdForUpdate(@Param("id") UUID id);
}
