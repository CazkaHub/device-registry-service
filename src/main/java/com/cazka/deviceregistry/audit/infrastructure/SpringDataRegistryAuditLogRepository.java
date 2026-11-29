package com.cazka.deviceregistry.audit.infrastructure;

import com.cazka.deviceregistry.audit.domain.AuditTargetType;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataRegistryAuditLogRepository
        extends JpaRepository<RegistryAuditLogJpaEntity, UUID> {

    Page<RegistryAuditLogJpaEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<RegistryAuditLogJpaEntity> findByTargetTypeOrderByCreatedAtDesc(
            AuditTargetType targetType, Pageable pageable);
}
