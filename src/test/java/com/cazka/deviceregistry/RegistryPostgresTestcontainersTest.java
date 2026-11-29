package com.cazka.deviceregistry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cazka.deviceregistry.device.domain.AwsIotControlPlanePort;
import com.cazka.deviceregistry.device.domain.DeviceStatus;
import com.cazka.deviceregistry.device.infrastructure.DeviceJpaEntity;
import com.cazka.deviceregistry.device.infrastructure.SpringDataDeviceRepository;
import com.cazka.deviceregistry.locker.domain.LockerAdminStatus;
import com.cazka.deviceregistry.locker.infrastructure.LockerJpaEntity;
import com.cazka.deviceregistry.locker.infrastructure.SpringDataLockerRepository;
import com.cazka.deviceregistry.station.domain.StationStatus;
import com.cazka.deviceregistry.station.infrastructure.SpringDataStationRepository;
import com.cazka.deviceregistry.station.infrastructure.StationJpaEntity;
import com.cazka.deviceregistry.support.TestJwtSupport;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class RegistryPostgresTestcontainersTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:18-alpine")
                    .withDatabaseName("cazka")
                    .withUsername("cazka_test")
                    .withPassword("cazka_test");

    @MockitoBean private AwsIotControlPlanePort awsIotControlPlane;

    @Autowired private SpringDataStationRepository stationRepository;
    @Autowired private SpringDataLockerRepository lockerRepository;
    @Autowired private SpringDataDeviceRepository deviceRepository;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add(
                "spring.sql.init.schema-locations",
                () -> "classpath:db/manual/001__create_registry_tables.sql");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("cazka.security.jwt.public-key", TestJwtSupport::publicKeyPem);
    }

    @Test
    void manualSqlEnforcesPartialUniqueIndexOneActiveDevicePerLocker() {
        Instant now = Instant.now();
        UUID stationId = UUID.randomUUID();
        stationRepository.saveAndFlush(
                new StationJpaEntity(
                        stationId,
                        "PG Station",
                        "Jl. Postgres 18",
                        StationStatus.ACTIVE,
                        "Asia/Jakarta",
                        now,
                        now));

        UUID lockerId = UUID.randomUUID();
        lockerRepository.saveAndFlush(
                new LockerJpaEntity(
                        lockerId, stationId, "L-PG1", LockerAdminStatus.ACTIVE, null, now, now));

        UUID d1 = UUID.randomUUID();
        deviceRepository.saveAndFlush(
                new DeviceJpaEntity(
                        d1,
                        lockerId,
                        DeviceStatus.ACTIVE,
                        "thing-" + d1,
                        "cert-" + d1,
                        "arn-" + d1,
                        "ChargeLockerDeviceStrictPolicy",
                        now,
                        null,
                        null));

        UUID d2 = UUID.randomUUID();
        assertThatThrownBy(() ->
                        deviceRepository.saveAndFlush(
                                new DeviceJpaEntity(
                                        d2,
                                        lockerId,
                                        DeviceStatus.ACTIVE,
                                        "thing-" + d2,
                                        "cert-" + d2,
                                        "arn-" + d2,
                                        "ChargeLockerDeviceStrictPolicy",
                                        now,
                                        null,
                                        null)))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(deviceRepository.findByLockerIdAndStatus(lockerId, DeviceStatus.ACTIVE))
                .isPresent();
    }
}
