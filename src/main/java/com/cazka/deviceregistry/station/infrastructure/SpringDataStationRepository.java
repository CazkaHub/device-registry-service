package com.cazka.deviceregistry.station.infrastructure;

import com.cazka.deviceregistry.station.domain.StationStatus;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataStationRepository extends JpaRepository<StationJpaEntity, UUID> {

    Page<StationJpaEntity> findByStatusOrderByCreatedAtDesc(
            StationStatus status, Pageable pageable);

    Page<StationJpaEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
