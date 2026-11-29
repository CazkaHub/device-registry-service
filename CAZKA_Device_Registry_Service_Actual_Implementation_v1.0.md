# CAZKA Device Registry Service — Actual Implementation Documentation (As-Built PRD)

| Field | Value |
|---|---|
| **Document ID** | `CAZKA-ASBUILT-REG-1.0` |
| **Service Name** | `device-registry-service` |
| **Runtime Port** | `8082` |
| **Root Package** | `com.cazka.deviceregistry` |
| **Architecture** | Lightweight Hexagonal Architecture (`station`, `locker`, `device`, `audit`, `config`, `common`) |
| **Tech Stack** | Java 25 (compiled with `-Dmaven.compiler.release=23` locally), Spring Boot `4.1.1`, Spring Cloud `2025.1.5`, PostgreSQL 18, AWS SDK for Java v2 (`software.amazon.awssdk:iot:2.59.3`), Nimbus JOSE + JWT `10.0.2`, Logstash Logback Encoder `8.1`, Spotless `3.11.0` |
| **Config Server** | `Infrastructure/config/device-registry-service.yml` (profiles: `postgres,jwt,aws-iot,observability`) |
| **Database Ownership** | `stations`, `lockers`, `devices`, `registry_audit_logs` on database `cazka` (`ddl-auto: validate`, manual SQL only) |
| **Verification Status** | `BUILD SUCCESS` — 64 Java files clean (Spotless Google Java Format AOSP), 5/5 tests PASS (H2 + MockMvc + mocked AWS IoT), 1 Testcontainers PostgreSQL 18 test ready (`disabledWithoutDocker = true`), `Infrastructure` 2/2 PASS |

---

## 1. Service Overview & Responsibility Boundaries

`device-registry-service` adalah *source of truth* administratif dan identitas perangkat keras dalam sistem CAZKA.

**Dimiliki & Dikelola (`Owned`):**
- Manajemen master data `stations` (`ACTIVE` / `INACTIVE`, timezone default `Asia/Jakarta`).
- Manajemen master data `lockers` per station (`label` unik per station, status administratif `ACTIVE` / `OUT_OF_SERVICE`, alasan `out_of_service_reason`).
- Provisioning, penggantian (*replace*), dan pencabutan (*revoke*) perangkat ESP32 (`devices`) terintegrasi dengan **AWS IoT Core Control Plane** (pembuatan Thing, pembuatan X.509 keys & certificate, attach strict IoT Policy, attach Thing Principal, dan pencabutan sertifikat `REVOKED`).
- Penyerahan *One-Time Credentials Bundle* (`mqttBrokerEndpoint`, `mqttPort`, `rootCaPem`, `deviceCertificatePem`, `privateKeyPem`) hanya sekali pada respons `API-REG-05` dan `API-REG-06` tanpa pernah menyimpan `privateKeyPem` ke database atau log.
- Resolusi konteks perangkat & otorisasi transaksi internal (`INT-REG-01`) untuk `core-service` dan `telemetry-service`.
- Pembaruan status administratif locker internal (`INT-REG-02`) yang dipanggil oleh `core-service` ketika operator mengubah status `OUT_OF_SERVICE` / `ACTIVE`.
- Pencatatan audit trail administratif pada `registry_audit_logs` (`API-REG-09`).

**Bukan Tanggung Jawab Service Ini (`Out of Scope`):**
- Tidak menyimpan status operasional real-time locker (`IDLE`, `CHARGING`, `OFFLINE`, `FAULT`) — milik `core-service` / `telemetry-service`.
- Tidak menerbitkan JWT atau mengelola user — hanya memverifikasi RS256 access token menggunakan public key dari `auth-service`.
- Tidak melakukan query lintas-tabel milik service lain (`sessions`, `cards`, `users`, `tariff_configs`).

---

## 2. Database Schema & Manual Migrations

- **Migration File**: `src/main/resources/db/manual/001__create_registry_tables.sql`
- **Migration Strategy**: Manual SQL only (`spring.jpa.hibernate.ddl-auto: validate`, tanpa Flyway/Liquibase). Log eksekusi dicatat di `src/main/resources/db/manual/MANUAL_MIGRATION_LOG.md`.

### Tabel & Constraint Utama
1. **`stations`**:
   - `id UUID PRIMARY KEY`, `name VARCHAR(100) NOT NULL`, `address TEXT NOT NULL`, `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`, `timezone VARCHAR(30) NOT NULL DEFAULT 'Asia/Jakarta'`, `created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()`, `updated_at TIMESTAMP WITH TIME ZONE`.
   - Check constraint `ck_stations_status IN ('ACTIVE', 'INACTIVE')`.
2. **`lockers`**:
   - `id UUID PRIMARY KEY`, `station_id UUID NOT NULL` (`FK -> stations.id`), `label VARCHAR(50) NOT NULL`, `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`, `out_of_service_reason TEXT`, `created_at`, `updated_at`.
   - Unique constraint `uq_lockers_station_label (station_id, label)`.
   - Check constraint `ck_lockers_status IN ('ACTIVE', 'OUT_OF_SERVICE')`.
   - Index `idx_lockers_station_id`.
3. **`devices`**:
   - `id UUID PRIMARY KEY`, `locker_id UUID NOT NULL` (`FK -> lockers.id`), `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`, `aws_thing_name VARCHAR(128) NOT NULL UNIQUE`, `aws_certificate_id VARCHAR(128) NOT NULL UNIQUE`, `aws_certificate_arn VARCHAR(255) NOT NULL UNIQUE`, `aws_iot_policy_name VARCHAR(128) NOT NULL`, `activated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()`, `revoked_at TIMESTAMP WITH TIME ZONE`, `revoked_reason VARCHAR(50)`.
   - Check constraints: `ck_devices_status IN ('ACTIVE', 'REVOKED')`, `ck_devices_revoked_reason IN ('REPLACED_BROKEN', 'LOST_OR_STOLEN', 'SECRET_KEY_MISSED')`.
   - **Partial Unique Index PostgreSQL 18**: `uq_devices_one_active_per_locker ON devices (locker_id) WHERE status = 'ACTIVE'` — menjamin maksimal 1 device `ACTIVE` per locker secara atomik di level database.
4. **`registry_audit_logs`**:
   - `id UUID PRIMARY KEY`, `actor_user_id UUID NOT NULL`, `action VARCHAR(50) NOT NULL`, `target_type VARCHAR(20) NOT NULL` (`STATION` | `LOCKER` | `DEVICE`), `target_id UUID NOT NULL`, `old_value TEXT`, `new_value TEXT`, `created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()`.
   - Indexes: `idx_registry_audit_logs_created_at (created_at DESC)`, `idx_registry_audit_logs_target_type (target_type, created_at DESC)`.

---

## 3. API Contracts (As-Built)

Seluruh public API memakai standard envelope `ApiResponse<T>` (`code`, `message`, `data`, `meta`, `timestamp`) dan `ApiErrorResponse` (`code`, `message`, `errors`, `timestamp`) serta propagasi header `X-Request-Id`.

### 3.1 Public Endpoints

| Contract ID | Method & Path | Role | Status & Code | Ringkasan Perilaku |
|---|---|---|---|---|
| `API-REG-01` | `GET /api/v1/stations` | `OWNER`, `OPERATOR` | `200 SUCCESS` | List paginated (`page`, `limit`, filter opsional `status`) beserta `totalLockers`. |
| `API-REG-02` | `POST /api/v1/stations` | `OWNER` | `201 STATION_CREATED` | Membuat station baru (default `status=ACTIVE`, `timezone=Asia/Jakarta`) + audit `CREATE_STATION`. |
| `API-REG-03` | `PATCH /api/v1/stations/{stationId}` | `OWNER` | `200 STATION_UPDATED` | Update parsial `name`, `address`, `status` + audit `UPDATE_STATION`. |
| `API-REG-04` | `GET /api/v1/stations/{stationId}/lockers` | `OWNER`, `OPERATOR` | `200 LOCKERS_FETCHED` | Daftar locker milik station terurut `label ASC` beserta ringkasan `activeDevice` (jika ada). |
| `API-REG-05` | `POST /api/v1/stations/{stationId}/lockers` | `OWNER` | `201 LOCKER_PROVISIONED` | Membuat locker + provisioning AWS IoT Core (Thing + X.509 cert + policy) + commit DB + audit `PROVISION_LOCKER` + mengembalikan `oneTimeCredentialsBundle`. Jika DB commit gagal, memanggil kompensasi `cleanupProvisionedDevice` di AWS IoT Core. |
| `API-REG-06` | `POST /api/v1/lockers/{lockerId}/replace-device` | `OWNER` | `200 DEVICE_REPLACED` | 3-step safe workflow: (1) lock locker `PESSIMISTIC_WRITE`, revoke cert lama di AWS IoT Core, commit status `REVOKED` + locker `OUT_OF_SERVICE`; (2) provision device baru di AWS IoT Core (jika gagal -> `502 ERR_AWS_IOT_SYNC_FAILED`, device lama tetap `REVOKED`); (3) commit device baru `ACTIVE` + audit `REPLACE_DEVICE` + kembalikan `oneTimeCredentialsBundle`. |
| `API-REG-07` | `POST /api/v1/devices/{deviceId}/revoke` | `OWNER` | `200 DEVICE_REVOKED` | Lock device `PESSIMISTIC_WRITE`, tolak `409 ERR_DEVICE_ALREADY_REVOKED` jika sudah `REVOKED`, revoke cert di AWS IoT Core, update DB + audit `REVOKE_DEVICE`. |
| `API-REG-08` | `PATCH /api/v1/lockers/{lockerId}` | `OWNER` | `200 LOCKER_UPDATED` | Update `label` locker dengan validasi unik per station (`409 ERR_DUPLICATE_LOCKER_LABEL`) + audit `UPDATE_LOCKER`. |
| `API-REG-09` | `GET /api/v1/registry/audit-logs` | `OWNER` | `200 SUCCESS` | List paginated riwayat audit registry (`page`, `limit`, filter opsional `targetType`). |

### 3.2 Internal Service-to-Service Endpoints

Internal endpoints menggunakan payload DTO langsung (tanpa wrapper `ApiResponse`) dan hanya dapat diakses dari jaringan internal VPC/Docker:

| Contract ID | Method & Path | Caller | Ringkasan Perilaku |
|---|---|---|---|
| `INT-REG-01` | `GET /internal/v1/devices/{deviceId}/context` | `core-service`, `telemetry-service` | Resolve `device -> locker -> station`. Unknown device -> `404 ERR_UNKNOWN_DEVICE`. Menentukan `isAllowedToTransact` & `rejectionCode` dengan prioritas: `REJECTED_DEVICE_REVOKED` > `REJECTED_LOCKER_OOS` > `REJECTED_STATION_INACTIVE`. |
| `INT-REG-02` | `PATCH /internal/v1/lockers/{lockerId}/service-status` | `core-service` | Mengubah status administratif locker (`ACTIVE` / `OUT_OF_SERVICE`), menyetel/menghapus `outOfServiceReason`, dan mencatat audit `SET_OOS` atau `SET_ACTIVE`. |

---

## 4. Security, Observability & Configuration

- **JWT & RBAC**: Verifikasi RS256 via `RsaJwtVerifier` (`com.nimbusds:nimbus-jose-jwt`), validasi `iss`, `exp`, `sub` (UUID), `username`, dan `role` (`OWNER` / `OPERATOR`). `SecurityConfig` membatasi akses tulis & audit log hanya untuk `ROLE_OWNER`, dan read-only station/locker untuk `OWNER` + `OPERATOR`.
- **Zero-Persistence Private Key**: `privateKeyPem` hanya berada di memori selama request `API-REG-05` / `API-REG-06`, tidak disimpan di DB, dan `OneTimeCredentialsBundleResponse.toString()` meredaksi semua PEM (`[REDACTED]`).
- **Logging & MDC**: `logback-spring.xml` memakai `LogstashEncoder` JSON dengan allowlist MDC (`requestId`, `service`, `environment`, `stationId`, `lockerId`, `deviceId`, `operation`, `outcome`).
- **Centralized Config**: `Infrastructure/config/device-registry-service.yml` menggunakan placeholder `CAZKA_*` dan `AWS_IOT_*`.

---

## 5. Verification Summary

- **Formatting**: `mvnw spotless:apply` — 64 file Java clean (Google Java Format AOSP).
- **Automated Tests**:
  - `DeviceRegistryServiceApplicationTests`: context load PASS.
  - `RegistryIntegrationTest` (4 test methods): mencakup `API-REG-01..09`, RBAC `OWNER` vs `OPERATOR`, duplicate label `409`, replace device + AWS failure compensation `502`, double-revoke `409`, `INT-REG-01` (semua rejection code + `404`), `INT-REG-02`, dan `X-Request-Id` — **4/4 PASS**.
  - `RegistryPostgresTestcontainersTest`: memverifikasi `001__create_registry_tables.sql` termasuk partial unique index `uq_devices_one_active_per_locker` pada `postgres:18-alpine` (`disabledWithoutDocker = true`, skipped saat Docker tidak aktif).
- **Infrastructure Config Server**: `mvnw test` pada `Infrastructure` — **2/2 PASS** dengan `config/device-registry-service.yml` terverifikasi termuat.
