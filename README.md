# CAZKA Device Registry Service (`device-registry-service`)

Layanan master data stasiun (`stations`), loker (`lockers`), lifecycle identitas & sertifikat ESP32 (`devices` + AWS IoT Core control plane), serta audit registry (`registry_audit_logs`).

## 1. Endpoints

| API ID | Method | Path | Akses | Deskripsi |
|---|---|---|---|---|
| `API-REG-01` | `GET` | `/api/v1/stations` | `OWNER`, `OPERATOR` | Daftar station dengan pagination & filter `status`. |
| `API-REG-02` | `POST` | `/api/v1/stations` | `OWNER` | Membuat station baru. |
| `API-REG-03` | `PATCH` | `/api/v1/stations/{stationId}` | `OWNER` | Memperbarui nama, alamat, atau status station. |
| `API-REG-04` | `GET` | `/api/v1/stations/{stationId}/lockers` | `OWNER`, `OPERATOR` | Daftar locker dan metadata device aktif pada station. |
| `API-REG-05` | `POST` | `/api/v1/stations/{stationId}/lockers` | `OWNER`, `OPERATOR` | Membuat locker + provisioning AWS IoT Thing/certificate/policy (one-time credential bundle). |
| `API-REG-06` | `POST` | `/api/v1/lockers/{lockerId}/replace-device` | `OWNER`, `OPERATOR` | Mencabut device lama permanen dan provisioning ESP32 baru untuk locker yang sama. |
| `API-REG-07` | `POST` | `/api/v1/devices/{deviceId}/revoke` | `OWNER`, `OPERATOR` | Mencabut sertifikat & akses device secara permanen. |
| `API-REG-08` | `PATCH` | `/api/v1/lockers/{lockerId}` | `OWNER`, `OPERATOR` | Memperbarui label locker (unik per station). |
| `API-REG-09` | `GET` | `/api/v1/registry/audit-logs` | `OWNER` | Melihat jejak audit registry dengan pagination & filter `targetType`. |
| `INT-REG-01` | `GET` | `/internal/v1/devices/{deviceId}/context` | Internal (`core`, `telemetry`) | Resolve konteks device/locker/station dan `isAllowedToTransact`. |
| `INT-REG-02` | `PATCH` | `/internal/v1/lockers/{lockerId}/service-status` | Internal (`core`) | Mengubah status administratif locker (`ACTIVE`/`OUT_OF_SERVICE`) dan mencatat audit. |

## 2. Konfigurasi & Spring Cloud Config

- Shared profiles: `postgres`, `jwt`, `aws-iot`, `observability`
- Service-specific config: `infrastructure/config/device-registry-service.yml`
- Port default: `8082` (`CAZKA_SERVER_PORT`)

## 3. Manual Database Migration

- Schema: `src/main/resources/db/manual/001__create_registry_tables.sql` (`ddl-auto: validate`, tanpa Flyway/Liquibase).
- Log eksekusi: `src/main/resources/db/manual/MANUAL_MIGRATION_LOG.md`.

## 4. Build, Format & Test

```bash
./mvnw spotless:apply
./mvnw clean verify
```
