---
document_id: CAZKA-PRD-REG-001
title: CAZKA Device Registry Service Product Requirements Document
version: "0.1"
status: draft_for_review
language: id-ID
last_updated: 2026-11-22
parent_document:
  document_id: CAZKA-PRD-GEN-ENG-001
  version: "1.1"
  title: CAZKA General & Engineering PRD
related_artifacts:
  - CAZKA_ERD_v0.4.dbml
  - CAZKA_Individual_Repository_PRD_Template_v0.8.md
repository: device-registry-service
service: Device Registry Service
port: 8082
runtime_environment: development
audience:
  - CAZKA project team
  - Backend developers
  - Frontend developers
  - Core Service developers
  - Infrastructure and IoT contributors
  - QA/integration contributors
  - AI assistants and coding agents
---

# CAZKA — Device Registry Service PRD

> Dokumen ini menetapkan requirement, batas tanggung jawab, kontrak API, model data, integrasi AWS IoT Core, serta panduan implementasi untuk repository `device-registry-service`. Dokumen ini merupakan turunan dari General & Engineering PRD v1.1 dan harus dibaca bersama API Schema, ERD v0.4, serta Enum Catalog.

## Instruksi untuk AI dan Kontributor

1. General & Engineering PRD v1.1 merupakan baseline induk. Keputusan produk dan engineering yang sudah disetujui tidak boleh diubah sepihak melalui PRD ini.
2. Pertahankan API ID, method, path, role, response envelope, enum, nama field, serta business rule dari kontrak yang berlaku. Ketidaksesuaian dengan ERD v0.4 atau keputusan terbaru harus dicatat sebagai reconciliation, bukan diselesaikan dengan asumsi.
3. Device Registry Service memiliki tabel `stations`, `lockers`, `devices`, dan `registry_audit_logs` pada satu PostgreSQL database `cazka`. Kepemilikan tabel bersifat logis; service lain tidak boleh mengakses tabel tersebut secara langsung.
4. Service tidak menyimpan device private key, certificate private material, AWS secret, atau credential bundle ke database, log, Git, maupun file artefak permanen.
5. Semua Java request/response DTO wajib berupa Java class biasa, bukan `record`. JPA Entity tidak boleh dikembalikan langsung sebagai response API.
6. Konfigurasi menggunakan YAML dan Spring Cloud Config Client. Service tidak mengambil secret langsung dari AWS Secrets Manager dan tidak menerima secret injection terpisah melalui environment variable.
7. Database migration dilakukan melalui SQL manual yang direview dan dieksekusi manual. Flyway, Liquibase, dan Hibernate auto-migration tidak digunakan.
8. Gunakan Logback + SLF4J dengan structured JSON dan MDC. Jangan mencatat private key, certificate private material, credential bundle, access token, atau seluruh request/response body.
9. API Registry tidak menjadi sumber kebenaran kondisi fisik door/lock/relay/occupancy. Kondisi tersebut dimiliki Session Service; status administratif station/locker dan identitas device dimiliki Registry.
10. Tidak ada endpoint baru atau perubahan payload tanpa pembaruan API Schema dan approval. Kontrak internal yang belum tersedia harus tetap berstatus `PENDING`.
11. Dokumen ini tidak mendefinisikan CI/CD maupun deployment.

## Status Keputusan

| Status | Makna |
|---|---|
| `DISETUJUI` | Ditentukan oleh General & Engineering PRD atau keputusan eksplisit pemilik proyek. |
| `PROPOSAL DISETUJUI` | Rekomendasi teknis telah disetujui sebagai standar engineering. |
| `PENDING` | Belum ada keputusan/kontrak final; implementasi yang bergantung padanya tidak boleh mengarang perilaku. |
| `NOT APPLICABLE` | Tidak relevan untuk Device Registry Service; alasannya harus dicantumkan. |
| `OUT OF SCOPE` | Bukan tanggung jawab Device Registry Service atau bukan fitur prototype. |

---

# 1. Kontrol Dokumen dan Riwayat Versi

| Atribut | Nilai |
|---|---|
| Nama dokumen | Device Registry Service PRD |
| Document ID | `CAZKA-PRD-REG-001` |
| Repository | `device-registry-service` |
| Service | Device Registry Service |
| Versi | `0.1` |
| Status | Draft untuk review |
| Parent document | General & Engineering PRD v1.1 |
| ERD baseline | CAZKA ERD v0.4 |
| Template baseline | Individual Repository PRD Template v0.8 |
| Port runtime lokal | `8082` |
| Runtime environment | `development` (satu-satunya runtime environment prototype) |
| Database | PostgreSQL 18, database tunggal `cazka` |
| Pemilik | Tim proyek CAZKA |
| Format | Markdown |

### 1.1 Riwayat Versi

| Versi | Tanggal | Perubahan | Status |
|---|---|---|---|
| 0.1 | 22 Nov 2026 | PRD individual pertama Device Registry Service berdasarkan General & Engineering PRD v1.1, API Schema, ERD v0.4, dan Enum Catalog. | Draft untuk review |

---

# 2. Referensi dan Source Artifacts

| Artefak | Versi/ID | Bagian yang digunakan | Catatan konsistensi |
|---|---|---|---|
| General & Engineering PRD | v1.1 | Repository topology, stack, ownership, provisioning/replacement, security, configuration, logging, testing. | Parent baseline. |
| API Schema | `Teks yang ditempel (1).txt` | `API-REG-01` sampai `API-REG-09` dan `INT-REG-01`. | Route/method/role dipertahankan; contoh ID dan beberapa detail integrasi perlu direkonsiliasi dengan ERD/decision terbaru. |
| ERD | `CAZKA_ERD_v0.4.dbml` | `stations`, `lockers`, `devices`, `registry_audit_logs`. | Sumber struktur tabel Registry. |
| ERD Review Notes | `CAZKA_ERD_v0.4_Review_Notes.md` | Single database, logical table ownership, partial unique index active device per locker, manual SQL constraints. | Tidak membuat schema/database terpisah. |
| Enum Catalog | `Markdown yang ditempel (1)(1).md` | `StationStatus`, `LockerAdminStatus`, `DeviceStatus`, `DeviceRevokeReason`, `UserRole`. | Enum lama perlu diselaraskan dengan keputusan terbaru; `DeviceStatus` yang disimpan pada ERD adalah `ACTIVE`/`REVOKED`. |
| MQTT Catalog | MQTT-01..05 pada General & Engineering PRD v1.1 Section 12.4. | Pemeriksaan batas interaksi Registry dengan Core/ESP32. | Registry bukan pemilik MQTT tap, hardware-state, command, display, atau telemetry. |
| Individual Repository PRD Template | v0.8 | Struktur dan kedalaman PRD individual. | Diikuti dan disesuaikan untuk Registry. |
| Core Service PRD | v0.1 | Pemanggilan `INT-REG-01`, manual unlock, dan orchestration. | Core menjadi consumer Registry; tidak memiliki data Registry. |

## 2.1 Kedudukan Service dalam Urutan Repository

`device-registry-service` adalah repository backend Registry sesuai susunan multi-repo CAZKA. Port lokalnya `8082`, sesuai konfigurasi yang diberikan dan General & Engineering PRD v1.1 Section 6.4. Dokumen ini mendefinisikan Registry sebagai pemilik master station, locker, device identity metadata, provisioning/replacement/revoke, serta registry audit.

---

# 3. Component Overview

Device Registry Service mengelola master data stasiun dan loker serta lifecycle identitas ESP32 yang terpasang pada loker. Service ini menjadi sumber kebenaran untuk identitas device yang dikenal, hubungan device–locker–station, status administratif station/locker, metadata AWS IoT Thing/certificate/policy, dan riwayat tindakan registry.

Registry juga mengintegrasikan AWS IoT Core control plane untuk membuat Thing, certificate, dan policy saat provisioning, serta melakukan revoke sertifikat pada proses replacement atau pelaporan perangkat hilang/dicuri. Setiap ESP32 memiliki identitas dan certificate unik. Credential bundle untuk konfigurasi perangkat hanya ditampilkan satu kali melalui response provisioning yang diamankan.

Registry digunakan oleh dashboard melalui API Gateway dan oleh Core/Telemetry melalui internal API untuk mendapatkan konteks device. Registry tidak mengatur transaksi Tap In/Tap Out, tidak mengelola session/occupancy aktual, dan tidak menjadi MQTT event processor.

## 3.1 Tujuan Service

1. Menyediakan master data station dan locker yang konsisten.
2. Menjaga hubungan satu station dengan banyak locker dan satu locker dengan histori device.
3. Menyediakan proses provisioning satu per satu untuk prototype.
4. Menyediakan proses replacement device pada locker yang sama tanpa menghapus histori device lama.
5. Menyediakan revoke permanen terhadap device certificate yang hilang, dicuri, atau diganti.
6. Menjamin setiap device aktif memiliki identity, Thing, certificate, dan policy yang sesuai.
7. Membatasi akses perangkat ke MQTT topic sesuai identitas perangkat melalui IoT policy.
8. Menyediakan `INT-REG-01` agar Core/Telemetry dapat memvalidasi device dan memperoleh context locker/station.
9. Mencatat tindakan registry penting agar perubahan master data dan lifecycle device dapat ditelusuri.
10. Menyediakan API audit yang sesuai hak akses OWNER.

## 3.2 Konsumen dan Provider

| Konsumen/provider | Arah | Kapabilitas | Contract | Catatan |
|---|---|---|---|---|
| `cazka-dashboard` melalui API Gateway | Dashboard → Registry | Daftar station, buat/update station, daftar locker/device aktif, provisioning locker, replace/revoke device, ubah label locker, lihat audit. | `API-REG-01` s.d. `API-REG-09`. | Public API hanya melalui Gateway. |
| `core-service` | Core → Registry | Resolve device ID ke locker/station dan validasi apakah transaksi diizinkan. | `INT-REG-01`. | Consumer internal. |
| `telemetry-service` | Telemetry → Registry | Resolve device context sebelum menautkan telemetry ke locker/station. | `INT-REG-01`. | `INT-REG-01` saat ini mencantumkan Core & Telemetry sebagai consumer. |
| AWS IoT Core control plane | Registry ↔ AWS | Membuat Thing/certificate/policy dan revoke certificate sesuai lifecycle. | AWS IoT control-plane SDK/API; detail adapter internal. | Bukan MQTT data-plane event flow. |
| Auth Service / API Gateway | Gateway/Auth → Registry | Identitas user dan role OWNER/OPERATOR pada public API. | Bearer access token dan security integration yang berlaku. | Registry tetap menegakkan otorisasi endpoint. |
| Session/Core | Registry ↔ domain service | Memastikan tidak ada sesi aktif sebelum menonaktifkan station, melakukan replacement, atau mengubah status service locker. | Kontrak pemeriksaan session/locker belum tersedia lengkap. | `PENDING`; Registry tidak boleh membaca tabel Session langsung. |

---

# 4. Responsibilities, Scope, dan Boundary

## 4.1 In Scope

1. Mengelola tabel master `stations`.
2. Mengelola tabel master `lockers` dan validasi keunikan label dalam satu station.
3. Mengelola metadata `devices`, termasuk AWS Thing name, certificate ID/ARN, policy name, status, activation time, revoke time, dan revoke reason.
4. Menyediakan daftar station dan locker beserta device aktif sesuai API Schema.
5. Membuat station dan memperbarui nama/alamat/status station.
6. Membuat locker baru sekaligus provisioning identitas ESP32 melalui API-REG-05.
7. Mengganti ESP32 untuk locker yang sama melalui API-REG-06.
8. Mencabut akses device melalui API-REG-07.
9. Memperbarui label locker melalui API-REG-08.
10. Menyediakan registry audit melalui API-REG-09.
11. Menyediakan `INT-REG-01` untuk resolve device context dan validasi izin transaksi.
12. Menegakkan uniqueness dan lifecycle constraints untuk active device per locker.
13. Mencatat audit action, actor, target, old value, new value, dan timestamp.
14. Mengintegrasikan AWS IoT Core control plane melalui adapter yang terisolasi.
15. Menerapkan timeout, retry untuk transient failure, redaction, logging, metrics, tracing, dan recovery untuk operasi Registry.

## 4.2 Out of Scope / Non-goals

| Area | Owner | Batas Registry |
|---|---|---|
| Login, token issue/refresh/logout, user master | Auth Service | Registry hanya memverifikasi identitas/role melalui security integration yang disepakati. |
| HTTP routing, gateway authentication edge, request routing | API Gateway | Registry tidak menjadi public entry point. |
| Tap classification dan orchestration | Core Service | Registry menyediakan device context; tidak memproses tap event. |
| Charging session, tap history, physical occupancy, door/lock/relay state | Session Service | Registry tidak menulis/membaca tabel Session secara langsung. |
| Card, UID hash, balance, wallet ledger | Card Service | Registry tidak menyimpan informasi kartu. |
| Tariff dan billing | Billing Service | Tidak mengelola tarif atau biaya. |
| Electrical telemetry, power curve | Telemetry Service | Tidak menyimpan time-series PZEM. |
| Dashboard UI | `cazka-dashboard` | Registry menyediakan API; UI dan state presentation bukan tanggung jawabnya. |
| ESP32 firmware dan local safety interlock | `cazka-esp32` | Registry menyiapkan credential; firmware mengelola RFID, reed switch, relay, solenoid, display, PZEM, dan local fail-safe. |
| AWS IoT MQTT event routing | Core/Telemetry/Messaging integration | Registry menggunakan control-plane management API; tidak menjadi subscriber MQTT-01/02/03 atau publisher MQTT-04/05. |
| Multi-locker per ESP32 | OUT OF SCOPE | Satu ESP32 untuk satu locker. |
| Mass/fleet provisioning otomatis | OUT OF SCOPE | Prototype melakukan provisioning manual satu per satu. |
| Menyimpan private key device | OUT OF SCOPE | Private key hanya ada pada credential bundle one-time dan konfigurasi perangkat yang diamankan. |

## 4.3 Data Ownership

<badge color="success">Memiliki empat tabel Registry</badge>

| Database | Tabel | Ownership | Tanggung jawab |
|---|---|---|---|
| `cazka` | `stations` | Registry | Identitas, alamat, timezone, status administratif station. |
| `cazka` | `lockers` | Registry | Identitas/label locker dan status administratif `ACTIVE`/`OUT_OF_SERVICE`. |
| `cazka` | `devices` | Registry | Metadata lifecycle ESP32 dan referensi AWS IoT Thing/certificate/policy. |
| `cazka` | `registry_audit_logs` | Registry | Audit provisioning, replacement, revoke, perubahan station/locker, dan status administratif sesuai action catalog. |

Semua tabel berada di satu PostgreSQL database fisik `cazka`. `TableGroup device_registry_service` pada ERD hanya menunjukkan logical ownership; tidak berarti Registry menggunakan database atau schema fisik tersendiri.

Registry tidak memiliki tabel `locker_operational_states`, `charging_sessions`, `tap_events`, atau `device_telemetries`. Nilai occupancy/door/lock/relay dari Session Service tidak boleh disalin menjadi source of truth Registry.

## 4.4 Repository Interaction

| Komponen | Interaksi | Data/contract | Larangan |
|---|---|---|---|
| API Gateway | Meneruskan API-REG-01..09 | Public HTTP API | Tidak boleh bypass authorization Registry. |
| Core Service | Memanggil INT-REG-01 | Device context dan `isAllowedToTransact` | Tidak boleh query tabel Registry langsung. |
| Telemetry Service | Memanggil INT-REG-01 | Device-to-locker/station context | Tidak boleh query tabel Registry langsung. |
| Session Service | Pengecekan session aktif sebelum operasi yang berisiko terhadap sesi | Kontrak internal belum terdaftar lengkap | Tidak boleh membaca `charging_sessions` melalui shared DB. |
| AWS IoT Core | Create Thing, certificate, policy; update/revoke certificate state | AWS IoT control plane | Private key tidak disimpan atau dicatat oleh Registry. |
| Auth Service | Menyediakan identitas user/role | OWNER/OPERATOR | Tidak ada FK fisik ke `users`; `actor_user_id` adalah logical UUID reference. |

---

# 5. Actors, Roles, dan Permissions

| Aktor | API/kapabilitas | Hak akses | Ketentuan |
|---|---|---|---|
| OWNER | API-REG-01, 04, 09 | Read station/locker, registry audit | Audit log dibatasi OWNER sesuai API Schema. |
| OWNER | API-REG-02, 03 | Create/update station | Hanya OWNER. |
| OWNER | API-REG-05, 06, 07, 08 | Provision, replace, revoke device, update locker label | Sesuai role pada API Schema. |
| OPERATOR | API-REG-01, 04 | Read station/locker | Tidak dapat membaca registry audit. |
| OPERATOR | API-REG-05, 06, 07, 08 | Provision, replace, revoke device, update locker label | Sesuai role pada API Schema; operasi sensitif wajib alasan/audit jika diwajibkan kontrak. |
| Core Service identity | INT-REG-01 | Read-only device context | Tidak boleh melakukan station/locker/device mutation melalui internal context endpoint. |
| Telemetry Service identity | INT-REG-01 | Read-only device context | Hanya untuk resolve context telemetry. |

Authorization wajib ditegakkan di backend. Dashboard yang menyembunyikan tombol tidak dianggap sebagai kontrol keamanan.

**Reconciliation role API-REG-09:** row endpoint dalam API Schema menetapkan OWNER, sedangkan contoh error menyebut “OWNER atau Auditor”. Enum `UserRole` yang tersedia hanya `OWNER` dan `OPERATOR`; role Auditor belum menjadi role aktif. PRD ini mengikuti OWNER saja sampai role Auditor disetujui dan ditambahkan ke Auth/API/Enum Catalog.

---

# 6. Architecture dan Dependencies

## 6.1 Architecture Style

Registry menggunakan Lightweight Hexagonal Architecture dengan package-by-feature dan layer. Domain station, locker, serta device lifecycle tidak boleh bergantung pada AWS SDK, Spring MVC, atau JPA secara langsung.

```text
HTTP Request (via API Gateway)
          |
          v
Station / Locker / Device / Audit Controller
          |
          v
Application Use Case
          |
          +-------------------------------+
          |                               |
          v                               v
Registry Domain                    AWS IoT Port
          |                               |
          v                               v
Repository Port                 AWS IoT Adapter / SDK
          |                               |
          v                               v
JPA Repository Adapter           AWS IoT Core Control Plane
          |
          v
PostgreSQL database: cazka
  +-- stations
  +-- lockers
  +-- devices
  +-- registry_audit_logs
```

`INT-REG-01` merupakan read-only internal use case yang membangun device context dari tabel yang dimiliki Registry. Proses provisioning dan replacement merupakan use case lintas database/AWS API sehingga membutuhkan compensation/recovery dan tidak boleh diasumsikan sebagai satu transaksi ACID lintas-resource.

## 6.2 Dependencies

| Dependency | Penggunaan | Status |
|---|---|---|
| Java 25 | Backend language | DISETUJUI |
| Spring Boot 4.1.1 | Application framework | DISETUJUI |
| Maven | Build tool | DISETUJUI |
| Spring Web | Public API dan INT-REG-01 | Standar backend |
| Spring Security | Auth/role authorization | Mengikuti security convention CAZKA |
| Spring Data JPA + Hibernate | Persistence tabel Registry | PROPOSAL DISETUJUI |
| PostgreSQL 18 | Database tunggal `cazka` | DISETUJUI |
| AWS SDK / IoT control-plane adapter | Create Thing, certificate, policy, revoke certificate | Integrasi wajib; SDK version dan exact client library mengikuti dependency compatibility review |
| Spring Cloud Config Client | YAML dan resolved secrets/config | DISETUJUI |
| Logback + SLF4J | Structured JSON logging | DISETUJUI |
| Micrometer + OpenTelemetry | Metrics dan distributed tracing | DISETUJUI |
| Amazon CloudWatch Logs/Metrics + AWS X-Ray | AWS observability backend | DISETUJUI |
| AWS IoT MQTT client | Registry tidak menerima/publish MQTT data plane | NOT APPLICABLE pada Registry; Core/Telemetry/transport owner menangani MQTT |

---

# 7. Business Flow dan Lifecycle

## 7.1 Station Creation — API-REG-02

1. OWNER mengirim nama, alamat, dan timezone station.
2. Registry memvalidasi field wajib dan format timezone.
3. Registry membuat `stations` dengan ID UUID, status awal `ACTIVE`, timezone sesuai request, dan timestamp UTC.
4. Registry mencatat audit action `CREATE_STATION` dengan actor, target, dan data baru.
5. API mengembalikan data station yang dibuat.
6. Jika role bukan OWNER atau validasi gagal, request ditolak dan tidak ada data station baru.

## 7.2 Station Update — API-REG-03

1. OWNER mengirim perubahan nama/alamat/status untuk `stationId` yang ada.
2. Registry memastikan station ditemukan dan memvalidasi nilai status (`ACTIVE`/`INACTIVE`).
3. Jika perubahan status menjadi `INACTIVE`, Registry wajib memastikan tidak ada sesi aktif di station tersebut melalui kontrak Session/Core yang sah. Registry tidak boleh query tabel `charging_sessions`.
4. Jika masih ada sesi aktif, kembalikan conflict sesuai API Schema `ERR_STATION_HAS_ACTIVE_SESSIONS`.
5. Jika perubahan dapat dilakukan, Registry memperbarui data dan mencatat old/new value pada audit.
6. API mengembalikan station yang diperbarui.

**PENDING:** kontrak internal untuk memeriksa active session pada station belum dicantumkan dalam API Schema.

## 7.3 Station and Locker Read — API-REG-01 / API-REG-04

1. Dashboard meminta daftar station dengan optional status filter, page, dan limit.
2. Registry mengembalikan station, jumlah locker, metadata pagination, dan timestamp.
3. Dashboard meminta daftar locker untuk `stationId` tertentu.
4. Registry mengembalikan label/status locker dan metadata `activeDevice` bila ada device aktif.
5. Device yang sudah REVOKED tetap tersedia pada histori internal, tetapi tidak boleh disajikan sebagai `activeDevice`.

## 7.4 Locker and Device Provisioning — API-REG-05

1. OWNER/OPERATOR memilih station dan mengirim label locker.
2. Registry memastikan station ada dan statusnya menerima proses provisioning.
3. Registry memvalidasi label unik dalam station yang sama.
4. Registry membuat identifier locker dan device baru.
5. Registry meminta AWS IoT Core membuat Thing, certificate, dan IoT policy dengan pembatasan topic untuk identitas perangkat tersebut.
6. Private key dihasilkan/diperoleh dalam proses provisioning dan hanya diteruskan sebagai bagian dari `oneTimeCredentialsBundle` pada response yang dilindungi TLS dan authorization.
7. Registry menyimpan metadata Thing/certificate/policy ke `devices`; private key tidak disimpan.
8. Registry menyimpan locker baru dan audit `PROVISION_LOCKER`.
9. API mengembalikan locker, metadata device, serta bundle one-time berisi broker endpoint, port, Root CA, device certificate, dan private key.
10. Petugas mengonfigurasi ESP32, menguji konektivitas MQTT, dan memastikan publish/subscribe yang diizinkan dapat berjalan sebelum penggunaan operasional.
11. Jika proses AWS IoT gagal, Registry tidak boleh meninggalkan locker/device aktif sebagian. Metadata DB harus dibatalkan sesuai kontrak API; resource AWS IoT yang telanjur dibuat harus menjalani compensating cleanup/reconciliation.

**Penting:** database dan AWS IoT Core tidak berbagi transaksi ACID. Perilaku kompensasi pada kegagalan di antara pembuatan Thing/certificate/policy dan commit database harus diuji serta dicatat. API Schema saat ini menyebut DB rollback; PRD ini tidak menganggap rollback database otomatis menghapus resource AWS IoT.

## 7.5 Device Replacement — API-REG-06

1. OWNER/OPERATOR mengirim `lockerId` dan reason, dengan nilai `REPLACED_BROKEN` sesuai contoh API.
2. Registry memastikan locker ditemukan dan tidak ada sesi aktif yang belum ditangani. Locker harus berada pada kondisi aman/maintenance (`OUT_OF_SERVICE`) sesuai prosedur operasional yang disetujui.
3. Relay harus OFF dan sesi aktif diselesaikan atau ditangani manual sebelum penggantian perangkat.
4. Registry mengidentifikasi device aktif lama.
5. Certificate device lama dicabut permanen di AWS IoT Core; record device lama disimpan dengan status `REVOKED`, `revoked_at`, dan `revoked_reason`.
6. Registry membuat Device ID/Thing/certificate/policy baru untuk locker yang sama.
7. Registry menyimpan metadata device baru dan memastikan hanya satu device berstatus ACTIVE pada locker tersebut.
8. Registry memperbarui referensi active device secara konseptual melalui device record aktif; ERD saat ini tidak menyimpan `active_device_id` di tabel `lockers`, sehingga active device diperoleh dengan query `devices` berstatus ACTIVE.
9. Registry mencatat audit `REPLACE_DEVICE` dengan old/new value.
10. API mengembalikan device lama yang dicabut, device baru, dan credential bundle one-time.
11. Locker baru dapat dikembalikan ke `ACTIVE` setelah ESP32 baru diuji dan kondisi fisik diverifikasi.

Jika revoke certificate lama berhasil tetapi pembuatan device baru gagal, device lama tidak boleh diaktifkan kembali. Locker tetap tidak tersedia untuk transaksi; proses recovery harus membuat identitas baru atau diselesaikan manual oleh petugas. Detail recovery untuk partial failure harus diuji.

## 7.6 Device Revoke — API-REG-07

1. OWNER/OPERATOR mengirim `deviceId` dan `reason` yang sesuai katalog `DeviceRevokeReason`.
2. Registry memastikan device ditemukan dan belum REVOKED.
3. Registry meminta AWS IoT Core mencabut akses certificate secara permanen.
4. Setelah revoke berhasil, Registry memperbarui `devices.status = REVOKED`, mengisi `revoked_at` dan `revoked_reason`.
5. Registry mempertahankan record device sebagai histori; device yang REVOKED tidak dapat diaktifkan kembali.
6. Registry mencatat `REVOKE_DEVICE` pada audit.
7. API mengembalikan status REVOKED.
8. Device yang sudah REVOKED menghasilkan `ERR_DEVICE_ALREADY_REVOKED` jika diminta revoke ulang.

## 7.7 Locker Label Update — API-REG-08

1. OWNER/OPERATOR mengirim label baru.
2. Registry memastikan locker ditemukan dan label baru tidak dipakai locker lain di station yang sama.
3. Registry memperbarui label dan `updated_at`.
4. Perubahan dicatat sebagai audit old/new value. Nama action audit final perlu diselaraskan dengan action catalog.

## 7.8 Registry Audit Read — API-REG-09

1. OWNER meminta audit dengan pagination dan optional `targetType`.
2. Registry mengembalikan audit log berisi actor, action, target type/ID, old/new value, dan waktu.
3. OPERATOR ditolak.
4. Role Auditor belum tersedia pada enum `UserRole`; akses API saat ini mengikuti OWNER saja.

## 7.9 Internal Device Context — INT-REG-01

1. Core atau Telemetry memanggil Registry menggunakan `deviceId`.
2. Registry mencari device dan relasi locker/station dari tabel yang dimiliki sendiri.
3. Registry mengembalikan status device, locker, station, serta `isAllowedToTransact`.
4. Device REVOKED menghasilkan `isAllowedToTransact = false` dan `REJECTED_DEVICE_REVOKED`.
5. Locker OUT_OF_SERVICE menghasilkan `isAllowedToTransact = false` dan `REJECTED_LOCKER_OOS`.
6. Device tidak dikenal menghasilkan `ERR_UNKNOWN_DEVICE`.
7. Context endpoint bersifat read-only dan tidak membuat/mengubah session, tap event, occupancy, atau telemetry.

---

# 8. Business Rules

| ID | Rule | Kondisi | Expected result | Status |
|---|---|---|---|---|
| REG-BR-01 | Satu station dapat memiliki banyak locker. | Locker dibuat dengan stationId valid. | `lockers.station_id` mereferensikan station pemilik. | DISETUJUI |
| REG-BR-02 | Label locker unik dalam satu station. | API-REG-05 atau API-REG-08. | Duplikasi ditolak dengan `ERR_DUPLICATE_LOCKER_LABEL`. | DISETUJUI |
| REG-BR-03 | Satu locker hanya boleh memiliki satu device ACTIVE pada satu waktu. | Provision/replacement. | Partial unique index menegakkan aturan ini. | DISETUJUI |
| REG-BR-04 | Riwayat device lama harus dipertahankan. | Replacement/revoke. | Record lama tidak dihapus; status menjadi REVOKED. | DISETUJUI |
| REG-BR-05 | REVOKED bersifat permanen. | Certificate/device telah revoked. | Device lama tidak diaktifkan kembali; replacement memakai ID dan certificate baru. | DISETUJUI |
| REG-BR-06 | Setiap ESP32 memiliki identity, Thing, certificate, dan private key unik. | Provisioning/replacement. | Tidak menggunakan credential antar-device. | DISETUJUI |
| REG-BR-07 | IoT policy membatasi device ke topic miliknya. | Provisioning/replacement. | Certificate tidak dapat publish/subscribe topic device lain. | DISETUJUI |
| REG-BR-08 | Private key hanya ditampilkan sekali dan tidak disimpan. | API-REG-05/06. | Tidak ada private key di DB, log, source repository, atau response berikutnya. | DISETUJUI |
| REG-BR-09 | Provisioning dilakukan manual satu per satu pada prototype. | Menambah locker/device. | Tidak ada mass/fleet provisioning otomatis. | DISETUJUI |
| REG-BR-10 | Penggantian device dilakukan setelah locker OOS, sesi ditangani, dan relay OFF. | API-REG-06. | Proses tidak berjalan pada locker yang masih aktif charging. | DISETUJUI |
| REG-BR-11 | Service status dan occupancy fisik adalah dua informasi berbeda. | Locker sedang digunakan atau OOS. | Registry memiliki admin status; Session memiliki occupancy dan hardware state. | DISETUJUI |
| REG-BR-12 | Perubahan status station ke INACTIVE tidak boleh memutus sesi aktif. | API-REG-03. | Jika station masih memiliki active session, return conflict. | DISETUJUI; mekanisme inter-service PENDING |
| REG-BR-13 | Credential certificate yang sudah dicabut tidak boleh dipakai. | Device berstatus REVOKED. | INT-REG-01 menolak transaksi. | DISETUJUI |
| REG-BR-14 | Operasi lifecycle registry harus dapat diaudit. | Create/update/provision/replacement/revoke/status change. | Audit actor, action, target, waktu, old/new value. | DISETUJUI; action catalog perlu reconciliation |
| REG-BR-15 | Registry tidak boleh membaca tabel service lain secara langsung. | Setiap integrasi. | Gunakan API/event resmi. | DISETUJUI |

---

# 9. Functional Requirements

| Requirement ID | Requirement | Priority | Acceptance criteria |
|---|---|---|---|
| FR-REG-01 | Station list | Must | OWNER/OPERATOR dapat mengambil daftar station dengan filter status dan pagination. |
| FR-REG-02 | Station creation | Must | Hanya OWNER dapat membuat station; name/address wajib; timezone disimpan; audit tercatat. |
| FR-REG-03 | Station update | Must | Hanya OWNER dapat mengubah station; ID tidak ditemukan ditolak; deactivation ditolak jika masih ada sesi aktif. |
| FR-REG-04 | Locker/device list | Must | API mengembalikan locker pada station dan active device metadata jika ada. |
| FR-REG-05 | Locker + device provisioning | Must | Locker, Thing, certificate, policy, dan metadata tersinkron; private key hanya muncul sekali; failure tidak meninggalkan active partial record. |
| FR-REG-06 | Device replacement | Must | Device lama REVOKED permanen; device baru memiliki identitas unik; locker history tetap ada; audit tercatat. |
| FR-REG-07 | Device revoke | Must | Certificate dicabut; DB status/reason/waktu diperbarui; revoke duplikat ditolak. |
| FR-REG-08 | Locker label update | Must | Label dapat diperbarui dan tetap unik per station. |
| FR-REG-09 | Registry audit access | Must | OWNER dapat membaca audit dengan pagination/filter; OPERATOR ditolak. |
| FR-REG-10 | Device context resolution | Must | INT-REG-01 mengembalikan context dan menolak unknown/revoked/OOS device/locker. |
| FR-REG-11 | Registry audit write | Must | Operasi lifecycle menyimpan actor/action/target/old/new/time sesuai ERD dan audit contract. |
| FR-REG-12 | IoT policy restriction | Must | Perangkat hanya dapat menggunakan topic yang diizinkan untuk identitasnya. |
| FR-REG-13 | Device identity history | Must | Device yang diganti/revoked tetap dapat ditelusuri berdasarkan locker. |

---

# 10. Public API Contract

Public API berada di belakang API Gateway. Route, HTTP method, role, dan response envelope dipertahankan sesuai API Schema. Semua response public menggunakan envelope standar CAZKA.

## 10.1 API-REG-01 — List Stations

| Atribut | Nilai |
|---|---|
| Method/path | `GET /api/v1/stations` |
| Access | OWNER, OPERATOR |
| Query | `page`, `limit`, optional `status` (`ACTIVE`/`INACTIVE`) |
| Tujuan | Mengambil daftar seluruh station. |

Response `data` berisi `id`, `name`, `address`, `status`, `timezone`, `totalLockers`; pagination menggunakan `meta.page`, `meta.limit`, `meta.totalItems`, `meta.totalPages`. Error relevan: `ERR_INVALID_QUERY_PARAM`, `ERR_UNAUTHORIZED`, `ERR_INVALID_PAGINATION` jika pagination invalid sesuai schema.

## 10.2 API-REG-02 — Create Station

| Atribut | Nilai |
|---|---|
| Method/path | `POST /api/v1/stations` |
| Access | OWNER |
| Request | `name`, `address`, `timezone` |
| Tujuan | Mendaftarkan station baru. |

Response code: `STATION_CREATED`. Data berisi `id`, `name`, `address`, `status`, `timezone`, `createdAt`. Error: `ERR_FORBIDDEN_ROLE`, `ERR_VALIDATION_FAILED`.

## 10.3 API-REG-03 — Update Station

| Atribut | Nilai |
|---|---|
| Method/path | `PATCH /api/v1/stations/{stationId}` |
| Access | OWNER |
| Request | `name`, `address`, `status` sesuai field pada schema. |
| Tujuan | Mengubah nama/alamat/status station. |

Response code: `STATION_UPDATED`. Error: `ERR_STATION_NOT_FOUND`, `ERR_STATION_HAS_ACTIVE_SESSIONS`. Status hanya menggunakan `ACTIVE`/`INACTIVE`. Perubahan tidak mengubah device atau locker record. Pemeriksaan active session harus menggunakan kontrak service terkait, bukan direct SQL ke tabel Session.

## 10.4 API-REG-04 — List Lockers by Station

| Atribut | Nilai |
|---|---|
| Method/path | `GET /api/v1/stations/{stationId}/lockers` |
| Access | OWNER, OPERATOR |
| Path parameter | `stationId` |
| Tujuan | Mengambil locker dan active device pada station. |

Response `data[]` berisi `lockerId`, `label`, `status`, `outOfServiceReason`, dan `activeDevice` bila ada. `activeDevice` dapat memuat `deviceId`, `awsThingName`, `awsCertificateId`, `status`, `activatedAt`. Error: `ERR_STATION_NOT_FOUND`.

Certificate ID bukan private credential, tetapi tetap tidak perlu ditulis ke application log. Private key tidak pernah dikembalikan pada endpoint list.

## 10.5 API-REG-05 — Provision Locker and ESP32

| Atribut | Nilai |
|---|---|
| Method/path | `POST /api/v1/stations/{stationId}/lockers` |
| Access | OWNER, OPERATOR |
| Request | `label` |
| Tujuan | Membuat locker sekaligus provisioning device baru. |

Response code: `LOCKER_PROVISIONED`. Data mencakup:

- `locker`: `id`, `stationId`, `label`, `status`.
- `device`: `id`, `awsThingName`, `awsCertificateId`, `status`.
- `oneTimeCredentialsBundle`: `mqttBrokerEndpoint`, `mqttPort`, `rootCaPem`, `deviceCertificatePem`, `privateKeyPem`.

Error relevan: `ERR_DUPLICATE_LOCKER_LABEL`, `ERR_AWS_IOT_PROVISIONING_FAILED`. API Schema memberi contoh rollback pembuatan locker/device saat provisioning AWS gagal.

**Security requirement:** credential bundle adalah data sangat sensitif. Response hanya boleh diberikan kepada role yang diizinkan melalui HTTPS; jangan simpan response body di log, tracing attribute, browser analytics, cache, database, atau retry history. UI harus menampilkan opsi simpan/download satu kali. Setelah bundle tidak tersedia lagi, proses recovery adalah revoke dan provisioning identitas baru, bukan mengambil private key lama.

## 10.6 API-REG-06 — Replace Device

| Atribut | Nilai |
|---|---|
| Method/path | `POST /api/v1/lockers/{lockerId}/replace-device` |
| Access | OWNER, OPERATOR |
| Request | `reason` (contoh `REPLACED_BROKEN`) |
| Tujuan | Mengganti ESP32 pada locker yang sama. |

Response code: `DEVICE_REPLACED`. Data mencakup `lockerId`, `revokedDeviceId`, metadata `newDevice`, dan `oneTimeCredentialsBundle`. Error: `ERR_LOCKER_NOT_FOUND`, `ERR_AWS_IOT_SYNC_FAILED`.

## 10.7 API-REG-07 — Revoke Device

| Atribut | Nilai |
|---|---|
| Method/path | `POST /api/v1/devices/{deviceId}/revoke` |
| Access | OWNER, OPERATOR |
| Request | `reason` sesuai `DeviceRevokeReason`, contoh `LOST_OR_STOLEN`. |
| Tujuan | Mencabut certificate dan access device. |

Response code: `DEVICE_REVOKED`. Data: `deviceId`, `status = REVOKED`, `revokedReason`, `revokedAt`. Error: `ERR_DEVICE_NOT_FOUND`, `ERR_DEVICE_ALREADY_REVOKED`.

## 10.8 API-REG-08 — Update Locker Label

| Atribut | Nilai |
|---|---|
| Method/path | `PATCH /api/v1/lockers/{lockerId}` |
| Access | OWNER, OPERATOR |
| Request | `label` |
| Tujuan | Mengubah label locker di Registry. |

Response code: `LOCKER_UPDATED`. Data: `lockerId`, `label`, `updatedAt`. Error: `ERR_DUPLICATE_LOCKER_LABEL`; error locker not found perlu dipastikan ada pada API Schema.

## 10.9 API-REG-09 — Read Registry Audit Logs

| Atribut | Nilai |
|---|---|
| Method/path | `GET /api/v1/registry/audit-logs` |
| Access | OWNER |
| Query | `page`, `limit`, optional `targetType` (`STATION`, `LOCKER`, `DEVICE`) |
| Tujuan | Melihat jejak audit registry. |

Response `data[]` berisi `id`, `actorUserId`, `action`, `targetType`, `targetId`, `oldValue`, `newValue`, `createdAt`. Error role: `ERR_FORBIDDEN_ROLE`.

**PENDING:** API Schema error example menyebut Auditor, tetapi role tersebut belum ada dalam `UserRole`. Untuk implementasi baseline, OWNER adalah satu-satunya role yang diberi akses.

---

# 11. Internal API Contract

## 11.1 INT-REG-01 — Resolve Device Context

| Atribut | Nilai |
|---|---|
| Method/path | `GET /internal/v1/devices/{deviceId}/context` |
| Consumer | Core Service dan Telemetry Service |
| Tujuan | Resolve device ID menjadi locker/station context serta validasi izin. |
| Operation | Read-only. |

Response sukses:

| Field | Makna |
|---|---|
| `deviceId` | UUID Device Registry. |
| `deviceStatus` | `ACTIVE` atau `REVOKED`. |
| `lockerId`, `lockerLabel` | Locker yang terkait dengan device. |
| `lockerStatus` | `ACTIVE` atau `OUT_OF_SERVICE`. |
| `stationId`, `stationName` | Station pemilik locker. |
| `stationStatus` | `ACTIVE` atau `INACTIVE`. |
| `isAllowedToTransact` | Hasil validasi izin transaksi. |

Failure behavior:

| Kondisi | Response/rejection |
|---|---|
| Device REVOKED | `isAllowedToTransact = false`, `REJECTED_DEVICE_REVOKED`. |
| Locker OUT_OF_SERVICE | `isAllowedToTransact = false`, `REJECTED_LOCKER_OOS`. |
| Device tidak dikenal | `isAllowedToTransact = false`, `ERR_UNKNOWN_DEVICE`. |
| Station INACTIVE | Tidak boleh mengizinkan transaksi; detail rejection code perlu dikonfirmasi pada internal schema. |

`INT-REG-01` tidak boleh mengembalikan credential bundle, private key, atau certificate private material.

---

# 12. MQTT Contract

**NOT APPLICABLE sebagai publisher/subscriber MQTT data plane.** Device Registry tidak menerima tap, hardware-state, telemetry, command, atau display melalui MQTT. Jalur AWS IoT Core yang dimiliki Registry adalah control plane management API untuk Thing/certificate/policy.

MQTT-01..05 tetap mengikuti General & Engineering PRD dan MQTT Catalog:

| Topic ID | Ownership Registry | Catatan |
|---|---|---|
| MQTT-01 tap | Consumer tidak langsung | Core memproses tap dan meminta Registry context melalui INT-REG-01. |
| MQTT-02 hardware-state | Consumer tidak langsung | Session/Core memperbarui operational state. |
| MQTT-03 telemetry | Consumer tidak langsung | Telemetry Service menerima telemetry dan dapat resolve context via INT-REG-01. |
| MQTT-04 command | Publisher tidak langsung | Core/transport mengirim command; Registry tidak membuat command. |
| MQTT-05 display | Publisher tidak langsung | Core/transport mengirim display; Registry tidak membuat receipt/display. |

Registry harus memastikan IoT policy yang terpasang memungkinkan device hanya mengakses topic miliknya. Nama topic, QoS, retained, payload, serta command tidak boleh diubah melalui PRD ini.

---

# 13. Data Model dan Persistence

## 13.1 ERD Ownership

Mengacu pada `CAZKA_ERD_v0.4.dbml`. Semua tabel berada dalam database `cazka` dan logical ownership Registry terdiri dari:

| Tabel | Kolom utama | Constraint/index penting |
|---|---|---|
| `stations` | `id UUID PK`, `name VARCHAR(100)`, `address TEXT`, `status VARCHAR(20)`, `timezone VARCHAR(30)`, `created_at`, `updated_at` | `status`: ACTIVE/INACTIVE; timezone default Asia/Jakarta. |
| `lockers` | `id UUID PK`, `station_id UUID`, `label VARCHAR(50)`, `status VARCHAR(20)`, `out_of_service_reason TEXT`, `created_at`, `updated_at` | Physical FK `station_id → stations.id`; unique `(station_id, label)`. |
| `devices` | `id UUID PK`, `locker_id UUID`, `status VARCHAR(20)`, `aws_thing_name`, `aws_certificate_id`, `aws_certificate_arn`, `aws_iot_policy_name`, `activated_at`, `revoked_at`, `revoked_reason` | Physical FK `locker_id → lockers.id`; Thing/certificate ID/ARN unique; partial unique index satu ACTIVE device per locker. |
| `registry_audit_logs` | `id UUID PK`, `actor_user_id UUID`, `action VARCHAR(50)`, `target_type VARCHAR(20)`, `target_id UUID`, `old_value JSONB`, `new_value JSONB`, `created_at` | `actor_user_id` logical reference ke Auth Service; tidak ada FK lintas-service. |

## 13.2 Status dan Identitas

| Entitas | Field | Active values/rules |
|---|---|---|
| Station | `stations.status` | `ACTIVE`, `INACTIVE`. |
| Locker | `lockers.status` | `ACTIVE`, `OUT_OF_SERVICE`; ini status administratif. |
| Device | `devices.status` | `ACTIVE`, `REVOKED`; REVOKED permanen. |
| Device | `revoked_reason` | `REPLACED_BROKEN`, `LOST_OR_STOLEN`, `SECRET_KEY_MISSED` sesuai katalog. |

Perlu dibedakan antara status record Device Registry dan lifecycle certificate AWS IoT. ERD hanya menyimpan `ACTIVE`/`REVOKED` sebagai status device. AWS dapat memiliki keadaan certificate lain seperti disabled/inactive, tetapi persistensi status non-permanen tersebut belum dimodelkan pada ERD/API dan berstatus `PENDING`; jangan menambah nilai ke `devices.status` tanpa reconciliation dan approval.

## 13.3 Audit Data

`registry_audit_logs` mencatat tindakan registry dengan actor user ID (logical reference), action, target type/ID, old value, new value, dan timestamp. Old/new value harus hanya berisi metadata yang aman. Jangan memasukkan private key, certificate private material, credential bundle, AWS secret, password, atau token.

Action yang secara eksplisit tercantum pada ERD:

- `CREATE_STATION`
- `PROVISION_LOCKER`
- `REPLACE_DEVICE`
- `REVOKE_DEVICE`
- `SET_OOS`
- `SET_ACTIVE`

Perubahan station name/address/status dan locker label juga perlu tercatat, tetapi action `UPDATE_STATION`/`UPDATE_LOCKER` belum tercantum dalam note action ERD. Tambahan action audit harus direkonsiliasi dengan Enum Catalog/ERD sebelum ditetapkan.

## 13.4 Aturan Database

1. Gunakan UUID sebagai primary key sebagaimana ERD.
2. Database tunggal adalah PostgreSQL 18 bernama `cazka`.
3. Jangan membuat database atau schema fisik terpisah untuk Registry tanpa approval.
4. Physical FK hanya untuk ownership-local relations: `lockers.station_id → stations.id` dan `devices.locker_id → lockers.id`.
5. `registry_audit_logs.actor_user_id` tidak memiliki FK fisik ke `users.id` karena Auth adalah logical owner terpisah.
6. Pastikan unique `(station_id, label)` untuk locker.
7. Tambahkan partial unique index `uq_devices_one_active_per_locker` pada `devices(locker_id) WHERE status = 'ACTIVE'` melalui manual SQL.
8. Pastikan `aws_thing_name`, `aws_certificate_id`, dan `aws_certificate_arn` unik.
9. Jangan menghapus device lama saat replacement/revoke.
10. Jangan menambah tabel credential/private key.

## 13.5 Manual SQL Migration

Lokasi script pada repository Registry: `src/main/resources/db/manual/`.

Contoh penamaan awal:

```text
src/main/resources/db/manual/
├── 001__create_registry_tables.sql
├── 002__add_registry_constraints.sql
└── README.md
```

Nama script di atas merupakan contoh urutan; saat tabel sudah dibuat pada database bersama, jangan jalankan ulang script create. Setiap perubahan schema harus memiliki PR, review, pre-check, forward SQL, post-check, dan rollback/recovery note. SQL dieksekusi manual oleh personel berwenang pada database `cazka`. Tidak ada schema migration saat aplikasi startup. Hibernate memakai `ddl-auto: validate`.

---

# 14. Engineering Implementation Convention — Registry Specific

## 14.1 Package/Folder Structure

Rekomendasi struktur untuk `device-registry-service`:

```text
device-registry-service/
├── src/
│   ├── main/
│   │   ├── java/com/cazka/registry/
│   │   │   ├── DeviceRegistryServiceApplication.java
│   │   │   ├── config/
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   ├── AwsIoTConfig.java
│   │   │   │   └── RestClientConfig.java
│   │   │   ├── common/
│   │   │   │   ├── api/response/
│   │   │   │   ├── exception/
│   │   │   │   ├── logging/
│   │   │   │   └── validation/
│   │   │   ├── station/
│   │   │   │   ├── api/
│   │   │   │   ├── application/
│   │   │   │   ├── domain/
│   │   │   │   └── infrastructure/
│   │   │   ├── locker/
│   │   │   │   ├── api/
│   │   │   │   ├── application/
│   │   │   │   ├── domain/
│   │   │   │   └── infrastructure/
│   │   │   ├── device/
│   │   │   │   ├── api/
│   │   │   │   ├── application/
│   │   │   │   ├── domain/
│   │   │   │   └── infrastructure/
│   │   │   ├── audit/
│   │   │   │   ├── api/
│   │   │   │   ├── application/
│   │   │   │   ├── domain/
│   │   │   │   └── infrastructure/
│   │   │   └── integration/
│   │   │       └── awsiot/
│   │   │           ├── port/
│   │   │           ├── adapter/
│   │   │           └── model/
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── logback-spring.xml
│   │       ├── certs/
│   │       │   └── AmazonRootCA1.pem
│   │       └── db/manual/
│   └── test/
│       └── java/com/cazka/registry/
│           ├── station/
│           ├── locker/
│           ├── device/
│           ├── audit/
│           └── integration/
├── pom.xml
├── mvnw
├── mvnw.cmd
└── README.md
```

## 14.2 Definisi Package

| Package | Tanggung jawab | Batas |
|---|---|---|
| `station` | Station API, use case, validation, repository dan entity station. | Tidak mengelola locker physical state atau session. |
| `locker` | Locker list/create/label update/admin status, uniqueness label, relasi station. | Tidak menyimpan door/lock/relay/occupancy. |
| `device` | Device identity metadata, provisioning, replacement, revoke, context lookup. | Tidak menyimpan private key. |
| `audit` | Penulisan dan pembacaan `registry_audit_logs`. | Tidak menyimpan secret atau raw credential. |
| `integration.awsiot.port` | Interface operasi control-plane IoT yang dibutuhkan domain/application. | Tidak mengekspos SDK AWS ke domain. |
| `integration.awsiot.adapter` | Implementasi AWS SDK/IoT control-plane calls. | Tidak menjalankan business rule station/locker. |
| `config` | Spring Security, AWS IoT client, HTTP client, property binding. | Tidak menyimpan plaintext secret di source. |
| `common` | Error/response/validation/logging yang dipakai lintas feature. | Hindari menampung business logic milik feature. |

## 14.3 Class/Module Responsibilities

| Class/module | Tanggung jawab | Boleh bergantung pada | Tidak boleh dilakukan |
|---|---|---|---|
| `StationController` | HTTP binding API-REG-01..03. | Station application use cases, DTO. | Query JPA langsung atau memanggil AWS SDK. |
| `LockerController` | HTTP binding API-REG-04,05,08. | Locker provisioning/list/update use cases. | Membuat certificate langsung di controller. |
| `DeviceController` | HTTP binding API-REG-06,07 dan INT-REG-01 sesuai route grouping. | Device application use cases. | Menulis metadata AWS secara manual. |
| `RegistryAuditController` | HTTP binding API-REG-09. | Audit query use case. | Mengekspos secret/credential dalam old/new JSON. |
| `CreateStationUseCase` | Validasi dan membuat station serta audit record. | Station repository port, audit port. | Menulis tabel Auth/Session. |
| `UpdateStationUseCase` | Memperbarui station; meminta verifikasi active session bila status menjadi INACTIVE. | Station repo, session-check port jika kelak disepakati, audit. | Query shared Session tables. |
| `ProvisionLockerUseCase` | Orkestrasi locker/device creation dan AWS IoT provisioning. | Locker/device repository, IoT management port, audit. | Menyimpan private key. |
| `ReplaceDeviceUseCase` | Menangani replacement dan revoke permanen device lama. | Device/locker repo, IoT management port, audit, session/maintenance validation contract. | Re-enable certificate lama setelah revoke. |
| `RevokeDeviceUseCase` | Revoke certificate dan update device metadata. | Device repository, IoT management port, audit. | Menghapus record lama. |
| `ResolveDeviceContextUseCase` | Menghasilkan response INT-REG-01. | Device/locker/station query ports. | Mengembalikan secret atau memodifikasi record. |
| `ListRegistryAuditUseCase` | Membaca audit berdasarkan filter/pagination. | Audit repository port. | Mengizinkan role yang tidak ada pada enum. |
| `AwsIotManagementPort` | Abstraksi create Thing/certificate/policy/revoke. | Domain-neutral request/result model. | Mengandung API/controller logic. |
| `AwsIotManagementAdapter` | Memanggil AWS IoT control-plane API. | AWS SDK, configuration properties. | Menulis ke database langsung. |
| `RegistryAuditWriter` | Membentuk audit entry aman dalam transaksi use case. | Audit repository. | Menyimpan credential bundle/private key ke JSONB. |
| `*Request` / `*Response` DTO | Boundary API/internal request/response. | Validation annotation dan primitive/value types yang aman. | Menjadi JPA Entity atau Java record. |
| `*Mapper` | Mengubah request/domain/entity/response. | DTO/domain/entity. | Membocorkan field secret ke API response yang bukan one-time provisioning response. |

Nama class di atas adalah rekomendasi struktur implementasi. API ID dan table ownership tetap berasal dari artefak kontrak.

## 14.4 Design Patterns

| Pattern | Penerapan | Alasan | Batas |
|---|---|---|---|
| Lightweight Hexagonal Architecture | Port repository dan AWS IoT management; adapter JPA/AWS. | Domain tidak bergantung pada provider eksternal. | Jangan membuat abstraksi berlapis tanpa kebutuhan. |
| Repository | Station/Locker/Device/Audit persistence ports/adapters. | Memisahkan domain/application dari JPA. | Repository hanya untuk tabel Registry. |
| Adapter | AWS IoT SDK control-plane adapter. | Isolasi integrasi AWS. | Tidak membuat adapter untuk dependency yang tidak digunakan. |
| Mapper | DTO ↔ domain ↔ JPA entity. | Memisahkan kontrak HTTP dari persistence. | Mapping harus eksplisit, termasuk filter secret. |
| Strategy/compensation workflow | Recovery provisioning/replacement jika beberapa langkah AWS/DB gagal. | Resource cloud dan DB tidak berbagi transaksi ACID. | Status workflow persistence tambahan belum disetujui; jangan membuat tabel operasi baru tanpa approval. |
| Dependency Injection | Constructor injection melalui Spring. | Testability dan dependency direction. | Hindari field injection. |

---

# 15. DTO, Domain Model, Entity, dan Validation

## 15.1 DTO Rules

- Semua request/response DTO merupakan Java class biasa, bukan `record`.
- Request DTO menggunakan Jakarta Bean Validation untuk field wajib, ukuran, dan format.
- Response DTO hanya memuat field yang termasuk API Schema.
- `privateKeyPem` hanya dapat muncul di `oneTimeCredentialsBundle` dari API-REG-05/06 dan tidak boleh berada pada DTO list/detail/audit lainnya.
- `rootCaPem` dan `deviceCertificatePem` hanya disertakan dalam one-time bundle sesuai API Schema.
- JPA Entity tidak boleh dikembalikan langsung sebagai response.

## 15.2 Domain Model

Model domain yang direkomendasikan:

- `Station`: station ID, name, address, status, timezone.
- `Locker`: locker ID, station ID, label, administrative status, out-of-service reason.
- `Device`: device ID, locker ID, device status, Thing/certificate/policy metadata, activation/revocation lifecycle.
- `RegistryAuditEntry`: actor, action, target, old/new safe metadata, occurred time.
- `DeviceCredentialBundle`: transient sensitive object untuk response satu kali; tidak persisten, tidak boleh memiliki `toString()` yang mengungkap isi.

## 15.3 Validation Rules

| Field/operation | Validation |
|---|---|
| Station `name` | Required, non-blank, maksimal sesuai `VARCHAR(100)`. |
| Station `address` | Required, non-blank. |
| Station `timezone` | Harus merupakan timezone ID yang valid; default ERD `Asia/Jakarta`. |
| Station `status` | Hanya `ACTIVE`/`INACTIVE`. |
| Locker `label` | Required, non-blank, maksimal 50 karakter, unik per `station_id`. |
| Locker `status` | Hanya `ACTIVE`/`OUT_OF_SERVICE`. |
| Device `status` | `ACTIVE`/`REVOKED`; REVOKED permanen. |
| Revoke reason | Harus sesuai `DeviceRevokeReason`. |
| `deviceId` | Harus UUID sesuai ERD; sample API yang memakai `dev-3003` perlu diselaraskan. |
| `targetType` audit query | `STATION`, `LOCKER`, atau `DEVICE`. |

---

# 16. AWS IoT Core Integration

## 16.1 Registry Control-Plane Operations

Registry menggunakan AWS IoT Core management API untuk operasi berikut:

1. Create Thing untuk identity device.
2. Create X.509 certificate/key pair sesuai mekanisme AWS IoT yang digunakan.
3. Create/attach IoT policy ke certificate/Thing.
4. Menyimpan metadata Thing name, certificate ID/ARN, policy name, dan status pada `devices`.
5. Revoke/disable certificate sesuai proses lifecycle; status REVOKED merupakan keputusan permanen pada domain Registry.
6. Menyediakan endpoint broker, MQTT port, Root CA, device certificate, dan private key sebagai one-time bundle pada provisioning/replacement.

## 16.2 Per-Device Identity dan IoT Policy

- Setiap ESP32 harus memiliki Device ID, Thing, certificate, dan private key unik.
- Policy yang terpasang harus membatasi publish/subscribe ke topic device tersebut saja, sesuai MQTT Catalog.
- Credential satu device tidak boleh dipakai device lain.
- Private key hanya dikirim satu kali melalui response provisioning/replacement yang dilindungi.
- Private key tidak disimpan pada `devices`, `registry_audit_logs`, file YAML, source repository, atau application logs.
- Field `aws_iot_policy_name` menyimpan nama policy yang digunakan oleh device.
- Strategi policy apakah membuat resource policy unik per device atau menggunakan policy template bersama dengan resource/topic substitution perlu konsisten dengan requirement pembatasan per-device; bentuk implementasi final dapat dipilih dalam desain AWS adapter selama hasil permission benar-benar per-device. Naming strategy perlu dicatat pada Infrastructure/AWS integration notes.

## 16.3 Certificate Lifecycle

| Domain device status | Perilaku |
|---|---|
| `ACTIVE` | Device terdaftar dan diizinkan memicu operasi sesuai locker/station status. |
| `REVOKED` | Device tidak diizinkan bertransaksi; certificate sudah dicabut permanen; record historis tetap ada. |

AWS IoT certificate dapat memiliki state control-plane yang berbeda dari enum domain Registry. Mekanisme sementara untuk menonaktifkan certificate tanpa revoke permanen belum direpresentasikan pada ERD/API. Jangan menambah status `INACTIVE` ke `devices.status` tanpa approval.

## 16.4 AWS Failure and Compensation

- Timeout/retry hanya untuk transient failure dan harus memiliki batas percobaan sesuai global convention.
- Retry operasi create Thing/certificate harus mencegah resource duplikat atau melakukan lookup/cleanup berdasarkan operasi yang sedang berjalan.
- Jika AWS provisioning gagal sebelum database commit, data locker/device baru tidak boleh aktif.
- Jika AWS resource berhasil dibuat tetapi penyimpanan DB gagal, lakukan compensating cleanup (revoke/delete resource yang baru dibuat sesuai kemampuan AWS API) dan catat kegagalan tanpa memasukkan secret ke log.
- Jika proses replacement telah me-revoke certificate lama namun pembuatan device baru gagal, jangan mengaktifkan kembali certificate lama. Locker harus tetap OOS sampai proses replacement baru selesai.
- Status rekonsiliasi partial failure yang persisten belum dimodelkan pada ERD; kebutuhan tabel/workflow tambahan berstatus `PENDING`. Untuk prototype, sediakan prosedur recovery operasional dan structured error/audit tanpa mengarang status baru pada `devices`.

---

# 17. Transaction Boundary dan Consistency

## 17.1 Database Transaction

- Operasi perubahan station/locker/device metadata dan audit yang berhubungan harus disimpan dalam satu transaksi database jika berada pada satu local service use case.
- `registry_audit_logs` harus commit bersama perubahan data Registry yang diaudit agar tidak ada perubahan tanpa audit atau audit sukses tanpa perubahan yang bersesuaian.
- `INT-REG-01` adalah read-only dan tidak membutuhkan transaksi write.
- Tidak ada transaksi database lintas-service.

## 17.2 AWS + Database Consistency

AWS IoT Core dan PostgreSQL tidak dapat ditutupi oleh satu transaksi ACID. Karena itu provisioning/replacement/revoke harus memperlakukan AWS operation sebagai external side effect dengan kompensasi/reconciliation.

| Operasi | Konsistensi wajib | Kegagalan |
|---|---|---|
| Provision | Locker/device tidak boleh berstatus aktif jika Thing/certificate/policy tidak terbentuk benar. | Rollback metadata DB dan cleanup AWS resource yang telah dibuat; jika cleanup gagal, tandai pada operational log dan lakukan manual reconciliation. |
| Replacement | Device lama REVOKED permanen setelah revoke; device baru ACTIVE hanya setelah berhasil dibuat dan metadata tersimpan. | Bila device baru gagal setelah old revoke, locker tetap OOS dan proses recovery harus membuat identitas baru. |
| Revoke | DB REVOKED hanya setelah hasil revoke AWS berhasil dikonfirmasi. | Jika AWS gagal, jangan mengklaim device sudah REVOKED; kembalikan error yang sesuai dan lakukan retry/manual handling. |
| Locker label/station update | Perubahan master data dan audit atomik. | Rollback local DB transaction jika audit/data write gagal. |

## 17.3 Concurrency

- Unique constraint `(station_id, label)` wajib menangani dua permintaan label sama secara bersamaan.
- Partial unique index `devices(locker_id) WHERE status='ACTIVE'` mencegah dua active device pada locker yang sama.
- Replacement harus mengambil lock/serialize perubahan untuk locker yang sama agar dua proses replacement tidak berjalan bersamaan.
- Database constraint merupakan perlindungan terakhir; validasi aplikasi saja tidak cukup.
- Idempotency key untuk API provisioning/replacement/revoke belum didefinisikan di API Schema. Tambahan idempotency contract masih `PENDING`.

---

# 18. Security dan Privacy Requirements

| ID | Requirement |
|---|---|
| REG-SEC-01 | Public API hanya melalui API Gateway dan memakai autentikasi/otorisasi CAZKA. |
| REG-SEC-02 | API-REG-02/03 hanya OWNER; API-REG-09 hanya OWNER sesuai access row kontrak. |
| REG-SEC-03 | API-REG-05/06/07/08 hanya OWNER/OPERATOR sebagaimana API Schema. |
| REG-SEC-04 | AWS IoT management credential/secret diperoleh melalui Spring Cloud Config; service tidak membaca AWS Secrets Manager langsung. |
| REG-SEC-05 | Config Server menjadi satu-satunya komponen yang memiliki izin membaca secret di AWS Secrets Manager sesuai General PRD. |
| REG-SEC-06 | Device certificate/private key unik untuk setiap ESP32. |
| REG-SEC-07 | Private key hanya disertakan pada provisioning/replacement one-time credential bundle. |
| REG-SEC-08 | Private key tidak disimpan di database, log, trace, source repository, YAML, maupun artifact permanen. |
| REG-SEC-09 | Certificate REVOKED tidak boleh diaktifkan kembali. Replacement menggunakan Device ID/certificate baru. |
| REG-SEC-10 | AWS IoT policy membatasi topic access sesuai identitas device. |
| REG-SEC-11 | Registry audit mencatat actor dan perubahan penting; old/new JSON hanya memuat metadata aman. |
| REG-SEC-12 | Service-to-service access untuk INT-REG-01 harus dibatasi ke caller internal yang sah; mekanisme identitas service final mengikuti security design CAZKA. |
| REG-SEC-13 | Provisioning response harus menggunakan TLS; response body credential tidak boleh dicatat, di-cache, atau diinstrumentasi sebagai attribute. |
| REG-SEC-14 | `actor_user_id` di audit adalah logical reference Auth; validasi actor dilakukan melalui authenticated principal, bukan trust pada userId dari request body. |

---

# 19. Error Handling, Resilience, dan Recovery

## 19.1 Error Mapping

| Kondisi | Error code/response dari API Schema |
|---|---|
| Status query tidak dikenal | `ERR_INVALID_QUERY_PARAM` |
| Role tidak berwenang | `ERR_FORBIDDEN_ROLE` |
| Data station tidak lengkap | `ERR_VALIDATION_FAILED` |
| Station tidak ditemukan | `ERR_STATION_NOT_FOUND` |
| Station masih punya active session saat mau INACTIVE | `ERR_STATION_HAS_ACTIVE_SESSIONS` |
| Station untuk locker list tidak ditemukan | `ERR_STATION_NOT_FOUND` |
| Label locker duplikat | `ERR_DUPLICATE_LOCKER_LABEL` |
| AWS provisioning gagal | `ERR_AWS_IOT_PROVISIONING_FAILED` |
| Locker tidak ditemukan pada replacement | `ERR_LOCKER_NOT_FOUND` |
| AWS revoke/create sync gagal saat replacement | `ERR_AWS_IOT_SYNC_FAILED` |
| Device tidak ditemukan | `ERR_DEVICE_NOT_FOUND` |
| Device sudah REVOKED | `ERR_DEVICE_ALREADY_REVOKED` |
| INT-REG-01 device tidak dikenal | `ERR_UNKNOWN_DEVICE` |
| INT-REG-01 device REVOKED | `REJECTED_DEVICE_REVOKED` |
| INT-REG-01 locker OOS | `REJECTED_LOCKER_OOS` |

Jangan mengembalikan AWS exception, ARN internal sensitif, credential, atau stack trace ke client. Error message eksternal harus menjelaskan tindakan yang dapat diambil tanpa membocorkan detail rahasia.

## 19.2 Retry

- Retry hanya untuk transient network/service failure.
- Maksimal awal mengikuti global convention CAZKA: 3 percobaan dengan exponential backoff.
- Validation error, permission denied, duplicate label, unknown entity, dan device already revoked tidak di-retry.
- Retry create Thing/certificate/policy harus idempotent secara implementasi atau didukung lookup/compensation; jangan membuat resource duplikat karena retry.
- Revoke retry harus memeriksa state aktual AWS IoT dan local device record agar repeated operation tidak menimbulkan inconsistency.

## 19.3 Recovery

- Jika database unavailable, jangan mengklaim provisioning/revoke berhasil.
- Jika AWS IoT unavailable, jangan mengubah local device record menjadi ACTIVE/REVOKED secara tidak benar.
- Jika certificate lama telah revoked dan replacement baru gagal, locker tetap OOS; petugas menyelesaikan provisioning ulang.
- Jika credential bundle hilang setelah response one-time, jangan mengambil atau mengembalikan private key lama; revoke device identity tersebut dan lakukan replacement/provisioning baru.
- Jika Config Server tidak tersedia dan service tidak dapat memperoleh konfigurasi/secret yang dibutuhkan, operasi AWS control plane tidak boleh berjalan dengan secret fallback hard-coded.

---

# 20. Logging, Audit, dan Observability

## 20.1 Logging Implementation

Gunakan Logback + SLF4J dengan structured JSON encoder dan MDC sesuai General & Engineering PRD v1.1. Log harus memuat timestamp UTC, level, service, environment, logger, message, requestId, traceId bila ada, operation, durationMs bila relevan, outcome, errorCode, serta context fields aman.

## 20.2 Operation Log Map

| Operation | Level normal | Level rejection/failure | Context fields aman |
|---|---|---|---|
| List stations/lockers | INFO atau DEBUG sesuai volume | WARN untuk invalid query; ERROR untuk persistence failure | requestId, actorUserId, page, filterStatus, stationId |
| Create/update station | INFO | WARN validation/authorization; ERROR persistence failure | requestId, actorUserId, stationId, operation, outcome |
| Provision locker/device | INFO untuk success (tanpa credential); WARN/ERROR untuk failure | ERROR jika AWS/DB consistency terganggu | requestId, actorUserId, stationId, lockerId, deviceId, thingName, operationStage, outcome, errorCode |
| Replace device | INFO untuk success | ERROR untuk failed revoke/create/compensation | requestId, actorUserId, lockerId, oldDeviceId, newDeviceId, operationStage, outcome |
| Revoke device | INFO untuk success | WARN jika already revoked; ERROR untuk AWS failure | requestId, actorUserId, deviceId, revokeReason, outcome |
| Resolve context | DEBUG/INFO sesuai volume | WARN untuk unknown/revoked/OOS | requestId, callerService, deviceId, lockerId, stationId, rejectionCode |
| Audit read | INFO/DEBUG sesuai volume | WARN authorization rejection | requestId, actorUserId, targetType, page |

**Dilarang dicatat:** `privateKeyPem`, raw credential bundle, AWS Secrets Manager values, access token, authorization header, certificate private material, Root CA/certificate PEM body, atau full response provisioning.

## 20.3 Audit vs Application Log

- `registry_audit_logs` adalah audit persisten untuk perubahan administratif/lifecycle.
- Logback application logs digunakan untuk debugging dan observability.
- Audit action harus di-commit bersama perubahan data yang diaudit.
- Application log tidak menggantikan audit table.
- Audit table tidak menggantikan application log.

## 20.4 Metrics dan Tracing

Metrics yang relevan:

- Jumlah station/locker/device aktif dan revoked (gauge/read-only aggregation metric).
- Jumlah provisioning sukses/gagal.
- Jumlah replacement sukses/gagal.
- Jumlah revoke sukses/gagal.
- Latency dan error rate AWS IoT control-plane operation.
- Jumlah INT-REG-01 request, response latency, dan rejection by reason.
- Database connection pool dan query latency.

Gunakan Micrometer + OpenTelemetry; logs/metrics/traces dikirim ke AWS CloudWatch Logs, CloudWatch Metrics, dan AWS X-Ray melalui CloudWatch Transaction Search sesuai platform observability CAZKA. Jangan menggunakan raw device credential, certificate ID sensitif, atau request body credential sebagai metric label/trace attribute. Numeric SLO dan alert threshold masih PENDING pada General PRD.

---

# 21. Configuration dan Single Runtime Environment

## 21.1 Environment

Satu-satunya runtime environment CAZKA prototype adalah `development`. Developer-local run menggunakan konfigurasi development dan bukan environment runtime terpisah. Automated test memakai Testcontainers/disposable database serta credential/IoT fixture khusus test.

## 21.2 Spring Configuration

Registry menggunakan `application.yml`; file `application.properties` tidak digunakan. YAML non-secret dan resolved secret properties disediakan melalui Spring Cloud Config Server pada repository `infrastructure`. Service tidak membaca AWS Secrets Manager langsung dan tidak menerima secret injection terpisah.

Contoh konfigurasi service (nilai secret tidak ditulis di repository):

```yaml
server:
  port: 8082

spring:
  application:
    name: device-registry-service
  threads:
    virtual:
      enabled: true
  datasource:
    url: jdbc:postgresql://${CAZKA_POSTGRES_HOST:localhost}:${CAZKA_POSTGRES_PORT:5432}/${CAZKA_POSTGRES_DATABASE:cazka}
    username: ${cazka.postgres.username}
    password: ${cazka.postgres.password}
    hikari:
      maximum-pool-size: 15
      minimum-idle: 5
      connection-timeout: 2000
  jpa:
    hibernate:
      ddl-auto: validate

aws:
  iot:
    region: ${CAZKA_AWS_REGION:ap-southeast-1}
    broker-endpoint: ${CAZKA_AWS_IOT_ENDPOINT}
    mqtt-port: 8883
    default-policy-name: ${CAZKA_AWS_IOT_POLICY_NAME:ChargeLockerDeviceStrictPolicy}
    root-ca-path: classpath:certs/AmazonRootCA1.pem
```

Catatan:
- `cazka.postgres.username` dan `cazka.postgres.password` adalah placeholder untuk resolved properties yang disediakan Spring Cloud Config dari backend secret yang disetujui. Secret value tidak boleh ditulis pada source YAML yang tersimpan di Git.
- AWS control-plane access properties/credentials juga diperoleh melalui Spring Cloud Config. Mekanisme identity/credential spesifik mengikuti keputusan secret-provider/security CAZKA; jangan menambahkan static credential hard-coded.
- `CAZKA_AWS_IOT_ENDPOINT` adalah endpoint AWS IoT Core untuk account/region terkait dan tidak boleh diganti dengan placeholder produksi yang tidak valid.
- Region default adalah `ap-southeast-1`; MQTT port `8883`; Root CA path mengikuti baseline.
- Registry memerlukan endpoint/broker/Root CA metadata untuk menyusun one-time device bundle, tetapi Registry tidak menjadi MQTT data-plane client.
- Konfigurasi URI dan client authentication ke Config Server mengikuti konfigurasi terpusat; port Config Server dan mekanisme client authentication masih PENDING pada General PRD.

## 21.3 Configuration Ownership

| Property group | Owner | Source |
|---|---|---|
| Server port/application name | Registry | Config YAML |
| PostgreSQL host/port/database | Infrastructure/Config Server | Config YAML; database `cazka` |
| PostgreSQL username/password | Infrastructure/Config Server | AWS Secrets Manager backend melalui Config Server |
| AWS region/endpoint/port/root CA path/default policy name | Infrastructure/Config Server | Config YAML |
| AWS IoT control-plane credentials/secret properties | Infrastructure/Config Server | Secret backend melalui Config Server |
| Device certificate/private key | Registry provisioning flow | Transient one-time bundle; tidak disimpan pada Config Server sebagai static device private key |

---

# 22. Non-Functional Requirements

| ID | Kategori | Requirement | Validasi |
|---|---|---|---|
| NFR-REG-REL-01 | Reliability | Provision/replacement/revoke tidak boleh menghasilkan device ACTIVE yang tidak memiliki Thing/certificate/policy valid. | AWS integration/failure tests. |
| NFR-REG-REL-02 | Consistency | Perubahan data Registry dan audit lokal commit secara konsisten. | DB integration test. |
| NFR-REG-REL-03 | Recovery | Partial AWS/DB failure harus memiliki compensation/manual recovery yang terdokumentasi. | Fault injection pada IoT adapter. |
| NFR-REG-SEC-01 | Security | Private key hanya one-time response dan tidak pernah disimpan/log. | Security/log inspection. |
| NFR-REG-SEC-02 | Least privilege | IoT policy membatasi akses topic per device; API role sesuai matrix. | Policy/security test. |
| NFR-REG-DATA-01 | Integrity | Satu ACTIVE device per locker dan label unik per station. | Concurrent DB integration test. |
| NFR-REG-AUD-01 | Auditability | Operasi mutasi registry dapat ditelusuri berdasarkan actor/action/target/waktu. | Audit inspection. |
| NFR-REG-MNT-01 | Maintainability | AWS SDK hanya berada pada adapter; domain/application dapat diuji tanpa AWS. | Unit test/mocking. |
| NFR-REG-OBS-01 | Observability | Log, metrics, traces membawa requestId dan safe resource IDs. | CloudWatch/log integration test. |
| NFR-REG-PERF-01 | Performance | Numeric latency/throughput target belum ditetapkan. | PENDING; ukur pada prototype. |
| NFR-REG-AVAIL-01 | Availability | Availability/RTO/RPO belum ditetapkan. | PENDING pada General PRD. |

---

# 23. Testing Strategy dan Test Matrix

## 23.1 Test Organization

```text
src/test/java/com/cazka/registry/
├── station/
│   ├── application/
│   ├── domain/
│   └── api/
├── locker/
│   ├── application/
│   ├── domain/
│   └── api/
├── device/
│   ├── application/
│   ├── domain/
│   └── integration/
├── audit/
└── integration/
    ├── persistence/
    ├── awsiot/
    └── api/
```

## 23.2 Testing Standards

- Unit test: JUnit 5 + Mockito.
- Integration test: Spring Boot Test + Testcontainers dengan disposable PostgreSQL.
- API contract test: berdasarkan API Schema untuk API-REG-01..09 dan INT-REG-01.
- AWS IoT adapter test: gunakan mock/stub pada unit test dan akun/resource development yang terisolasi untuk pengujian integrasi bila tersedia.
- Security test: role authorization, one-time credential disclosure, redaction, IoT policy permission.
- Concurrency test: duplicate locker label dan simultaneous device replacement/provisioning.
- Jangan menggunakan AWS private key/credential asli pada automated test umum.

## 23.3 Mandatory Test Matrix

| Test ID | Jenis | Scenario | Expected result |
|---|---|---|---|
| REG-T01 | API | OWNER membuat station dengan field valid. | Station dibuat ACTIVE dan audit tercatat. |
| REG-T02 | Security | OPERATOR mencoba API-REG-02. | Ditolak `ERR_FORBIDDEN_ROLE`; tidak ada station dibuat. |
| REG-T03 | API | Membuat station dengan name/address kosong. | `ERR_VALIDATION_FAILED`. |
| REG-T04 | API | Meminta daftar station dengan status invalid. | `ERR_INVALID_QUERY_PARAM`. |
| REG-T05 | DB/API | Dua locker dengan label sama pada station yang sama. | Request kedua ditolak `ERR_DUPLICATE_LOCKER_LABEL`. |
| REG-T06 | DB/API | Dua locker dengan label sama pada station berbeda. | Diperbolehkan karena uniqueness scoped by station. |
| REG-T07 | API | API-REG-04 untuk station tidak dikenal. | `ERR_STATION_NOT_FOUND`. |
| REG-T08 | AWS integration | Provision locker + Thing + certificate + policy berhasil. | Metadata DB tersimpan; bundle one-time dikembalikan; audit ada. |
| REG-T09 | Security | Inspect DB/log/traces setelah provisioning. | Tidak ada private key/credential bundle tersimpan atau tercatat. |
| REG-T10 | AWS failure | AWS provisioning gagal sebelum commit. | Tidak ada locker/device aktif parsial; cleanup/recovery sesuai prosedur. |
| REG-T11 | API | Provision locker dengan label duplikat. | `ERR_DUPLICATE_LOCKER_LABEL`; tidak ada resource AWS baru dibuat. |
| REG-T12 | DB concurrency | Dua replacement paralel pada locker sama. | Hanya satu operasi dapat mengubah active device. |
| REG-T13 | Lifecycle | Replacement sukses. | Device lama REVOKED permanen; device baru ACTIVE; histori lama terjaga. |
| REG-T14 | AWS failure | Old cert berhasil revoked, create new device gagal. | Old cert tetap REVOKED; locker tetap OOS; tidak ada pengaktifan ulang credential lama. |
| REG-T15 | API | Revoke device valid. | AWS certificate revoked; status DB REVOKED; audit tercatat. |
| REG-T16 | API | Revoke device yang sudah REVOKED. | `ERR_DEVICE_ALREADY_REVOKED`. |
| REG-T17 | API | Revoke device yang tidak ditemukan. | `ERR_DEVICE_NOT_FOUND`. |
| REG-T18 | API | Update locker label menjadi duplikat. | `ERR_DUPLICATE_LOCKER_LABEL`; label lama tidak berubah. |
| REG-T19 | Security | OPERATOR mencoba API-REG-09. | Ditolak; audit log tidak dikirim. |
| REG-T20 | Internal API | Resolve ACTIVE device, ACTIVE locker/station. | `isAllowedToTransact = true`. |
| REG-T21 | Internal API | Resolve REVOKED device. | `isAllowedToTransact = false`, `REJECTED_DEVICE_REVOKED`. |
| REG-T22 | Internal API | Resolve locker OUT_OF_SERVICE. | `isAllowedToTransact = false`, `REJECTED_LOCKER_OOS`. |
| REG-T23 | Internal API | Unknown device ID. | `ERR_UNKNOWN_DEVICE`. |
| REG-T24 | Cross-service | Deactivate station saat ada active session. | Conflict sesuai API; Registry tidak query Session table langsung. |
| REG-T25 | Audit | Update station/locker. | Perubahan memiliki actor, target, before/after yang aman; action naming mengikuti keputusan audit final. |
| REG-T26 | Config | Config Server/secret tidak tersedia. | Aplikasi/operasi yang membutuhkan secret gagal secara aman; tidak fallback ke hard-coded credential. |
| REG-T27 | Security | IoT policy test antar-device. | Device A tidak dapat publish/subscribe topic Device B. |

---

# 24. Acceptance Criteria dan Definition of Done

Device Registry Service dapat dinyatakan memenuhi PRD apabila:

1. API-REG-01..09 diimplementasikan sesuai method/path/role/schema yang telah direkonsiliasi.
2. INT-REG-01 menyediakan device context untuk Core dan Telemetry tanpa direct DB access lintas-service.
3. Tabel Registry sesuai ERD v0.4 dan berada di database tunggal `cazka`.
4. Satu locker tidak memiliki lebih dari satu device ACTIVE.
5. Locker label unik dalam station yang sama.
6. Provisioning menghasilkan identitas IoT unik dan per-device restricted policy.
7. Credential bundle hanya muncul satu kali pada provisioning/replacement response dan private key tidak tersimpan/logged.
8. Replacement mempertahankan histori device lama dan revoke certificate lama secara permanen.
9. Revoke device mengubah status domain menjadi REVOKED setelah AWS IoT revoke berhasil.
10. Registry audit mencatat perubahan lifecycle penting dengan actor/action/target/old/new/time.
11. Status station/locker administratif tidak dicampur dengan occupancy/hardware state Session.
12. AWS/DB partial failures memiliki compensation/recovery path yang diuji dan tidak mengaktifkan device setengah terprovision.
13. Semua Java DTO menggunakan class biasa, bukan record; DTO/entity/domain dipisahkan.
14. Logging menggunakan Logback + SLF4J JSON/MDC dan tidak membocorkan credential.
15. Konfigurasi menggunakan YAML dan Spring Cloud Config; secret tidak dibaca langsung dari AWS Secrets Manager oleh service.
16. Manual SQL migration terdokumentasi; Hibernate `ddl-auto: validate`; tidak ada Flyway/Liquibase/auto migration.
17. Unit, integration, API contract, AWS adapter, security, concurrency, dan failure tests yang wajib lulus.
18. General PRD, API Schema, ERD, Enum Catalog, dan PRD consumer diselaraskan sebelum contract status dinyatakan final.

---

# 25. Risks, Assumptions, dan Constraints

| ID | Risk/assumption/constraint | Impact | Mitigation/validation | Status |
|---|---|---|---|---|
| REG-R01 | DB dan AWS IoT control plane tidak berbagi transaksi ACID. | Resource cloud dan metadata DB bisa tidak sinkron. | Compensation, lookup, cleanup, manual reconciliation, failure tests. | Wajib ditangani |
| REG-R02 | Private key hanya tampil satu kali. | Jika hilang, device tidak dapat dikonfigurasi ulang dengan key lama. | Revoke identity dan provision device identity baru. | DISETUJUI |
| REG-R03 | API provisioning belum menyatakan idempotency key. | Client retry dapat membuat duplicate Thing/certificate/locker jika tidak ditangani. | Definisikan idempotency/operation strategy; contract change PENDING. | PENDING |
| REG-R04 | Penggantian device memerlukan pengecekan active session dan OOS coordination. | Replacement saat session masih berjalan dapat mengganggu transaksi/perangkat. | Internal contract dengan Session/Core; jangan query tabel langsung. | PENDING contract |
| REG-R05 | API-REG-03 menolak deactivate station yang punya active session, tetapi contract check belum ada. | Data integrity dan active session safety. | Tambahkan/konfirmasi internal validation contract. | PENDING |
| REG-R06 | API-CORE-02 mengubah service status locker, tetapi owner data adalah Registry dan internal mutation contract belum ada. | Core tidak boleh menulis tabel Registry secara langsung. | Definisikan internal Registry operation sebagai reconciliation sebelum implementasi API-CORE-02 final. | PENDING |
| REG-R07 | API-REG-09 menyebut Auditor pada error example, tetapi enum hanya OWNER/OPERATOR. | Ambiguitas authorization. | Ikuti role row OWNER sampai role Auditor disetujui. | PENDING reconciliation |
| REG-R08 | API sample station/locker/device IDs memakai string seperti `st-1001`, `loc-003`, `dev-3003`, sementara ERD memakai UUID. | Serialization/validation/DB mapping tidak konsisten. | Tetapkan format UUID atau ubah ERD secara eksplisit; jangan coercion diam-diam. | PENDING reconciliation |
| REG-R09 | ERD action list audit belum mencakup station/locker update. | Perubahan data dapat tidak mempunyai action yang konsisten. | Rekonsiliasi action catalog untuk `UPDATE_STATION`/`UPDATE_LOCKER` atau nama final. | PENDING |
| REG-R10 | Temporary inactive/disabled AWS certificate state tidak tercermin pada `devices.status`. | Operasi disable sementara tidak bisa dibedakan dari active/revoked pada domain. | Jangan tambahkan status baru tanpa ERD/API approval. | PENDING |
| REG-R11 | Mekanisme policy per device (policy resource unik atau shared policy template dengan substitution) belum ditentukan. | Kesalahan scope dapat membuka topic device lain. | Policy test wajib membuktikan least privilege; final resource naming strategy dapat ditetapkan pada AWS adapter design. | PENDING implementation detail |
| REG-R12 | Config Server client authorization mechanism belum final pada General PRD. | Client dapat berpotensi meminta konfigurasi aplikasi lain jika tidak dibatasi. | Selesaikan per-application authorization sebelum credential dibagikan. | PENDING parent dependency |
| REG-R13 | Numeric SLO/latency/availability belum disepakati. | Acceptance performa terukur belum dapat ditentukan. | Catat baseline setelah prototype measurement. | PENDING |

---

# 26. Pending Decisions dan Reconciliation Checklist

| ID | Decision/contract needed | Dampak | Status |
|---|---|---|---|
| REG-P01 | Final UUID representation untuk stationId/lockerId/deviceId pada API response/request. | API Schema ↔ ERD. | PENDING |
| REG-P02 | Internal contract untuk check station/locker active session sebelum deactivation/replacement/OOS. | Registry ↔ Session/Core. | PENDING |
| REG-P03 | Internal mutation contract agar Core dapat meminta Registry mengubah `lockers.status` tanpa direct DB. | API-CORE-02 ↔ Registry. | PENDING |
| REG-P04 | Provisioning/replacement idempotency key dan partial-operation recovery semantics. | API Schema, database, AWS IoT adapter. | PENDING |
| REG-P05 | Audit action values untuk update station dan locker label/status. | ERD/Enum/API audit. | PENDING |
| REG-P06 | API-REG-09 authorization: OWNER saja atau Auditor role baru. | Auth/API/Enum. | PENDING; baseline implementasi OWNER saja. |
| REG-P07 | Temporary certificate INACTIVE state perlu dimodelkan atau cukup mengandalkan control-plane transient state. | Device lifecycle/ERD/API. | PENDING |
| REG-P08 | AWS IoT policy resource strategy per device. | AWS IoT provisioning. | PENDING implementation detail |
| REG-P09 | Exact AWS SDK version/control-plane client and authentication approach provided by Config Server. | Maven/config/security. | PENDING |
| REG-P10 | Registry audit retention/archival policy. | Audit storage/operations. | PENDING |

## 26.1 Reconciliation terhadap Artefak

| Artefak | Update/konfirmasi yang diperlukan |
|---|---|
| API Schema | Selaraskan ID examples menjadi UUID sesuai ERD; lengkapi error locker not found untuk API-REG-08; konfirmasi API-REG-09 OWNER/Auditor; definisikan idempotency provisioning/replacement/revoke; tambahkan internal contract untuk deactivation/replacement/OOS checks. |
| ERD | Pertahankan empat tabel Registry; verifikasi unique Thing/certificate ID/ARN; pastikan partial unique active device per locker; pertimbangkan status sementara hanya jika disetujui. |
| Enum Catalog | Pertahankan StationStatus, LockerAdminStatus, DeviceStatus, DeviceRevokeReason, UserRole; rekonsiliasi action audit UPDATE_STATION/UPDATE_LOCKER; jangan menambahkan Auditor atau certificate INACTIVE sebagai enum aktif tanpa approval. |
| General & Engineering PRD | Pastikan API-CORE-02 service status mengubah data melalui Registry contract, bukan direct table write; definisikan orchestration active-session checks. |
| Core Service PRD | Pastikan INT-REG-01 dipanggil untuk device context; semua update master locker status melalui Registry-owned API/internal contract. |
| Telemetry Service PRD | Gunakan INT-REG-01 untuk resolve `deviceId`; jangan mengakses tabel Registry secara langsung. |
| Infrastructure PRD/config | Pastikan AWS IoT control-plane secret properties disediakan melalui Config Server; client authorization membatasi akses sesuai application name. |

---

# 27. Glossary

| Istilah | Definisi |
|---|---|
| Station | Lokasi fisik yang memiliki satu atau lebih locker. |
| Locker | Satu unit ruang/pintu charging yang dilayani satu ESP32 aktif. |
| Device | ESP32 identity yang terkait dengan satu locker. |
| AWS Thing | Representasi perangkat pada AWS IoT Core. |
| X.509 certificate | Identitas sertifikat yang digunakan perangkat untuk autentikasi mTLS. |
| Private key | Kunci privat device; hanya tersedia melalui credential bundle one-time, tidak disimpan Registry. |
| IoT policy | Policy yang membatasi hak publish/subscribe device pada topic yang diizinkan. |
| Provisioning | Proses membuat locker/device identity dan resource AWS IoT terkait. |
| Replacement | Penggantian device lama dengan identity/certificate baru pada locker sama. |
| Revoke | Pencabutan permanen certificate/device identity. |
| OOS | Out of Service; status administratif locker yang menolak transaksi baru. |
| Logical ownership | Kepemilikan tabel/domain per service walaupun satu database fisik dipakai bersama. |
| One-time credential bundle | Response provisioning/replacement yang memuat parameter koneksi serta device certificate/private key dan hanya boleh diambil satu kali. |

---

# 28. Review Notes

1. PRD ini mengikuti General & Engineering PRD v1.1, ERD v0.4, API Schema, dan Enum Catalog yang tersedia.
2. Device Registry memiliki empat tabel: `stations`, `lockers`, `devices`, dan `registry_audit_logs`; seluruh tabel berada dalam satu database `cazka`.
3. Registry tidak memiliki tabel occupancy, session, tap, card, wallet, tariff, atau telemetry.
4. API-REG-01..09 dan INT-REG-01 dipertahankan; tidak ada endpoint provisioning/replacement baru yang ditambahkan.
5. API-REG-05/06 one-time credential response mengikuti API Schema, tetapi implementasi wajib mencegah private key masuk ke storage/log/trace/cache.
6. AWS IoT + DB consistency diperlakukan sebagai distributed side effect dengan compensation/recovery; DB rollback tidak otomatis membatalkan resource AWS yang sudah dibuat.
7. API-REG-09 role example tidak konsisten dengan row access/Enum; baseline sementara OWNER saja.
8. API sample IDs tidak konsisten dengan UUID ERD; ditandai PENDING, bukan dikonversi diam-diam.
9. API-CORE-02 locker status mutation dan active-session check belum memiliki kontrak Registry internal yang cukup; tetap PENDING.
10. Dokumen tidak mendefinisikan CI/CD maupun deployment.

**Status akhir dokumen: Draft for Review.** API Schema, ERD, dan Enum Catalog harus direkonsiliasi sebelum seluruh implementasi dinyatakan contract-final.
