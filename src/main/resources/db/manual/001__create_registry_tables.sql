-- ============================================================================
-- Migration: 001__create_registry_tables.sql
-- Service:   device-registry-service
-- Database:  cazka (PostgreSQL 18)
-- Purpose:   Create Registry-owned tables stations, lockers, devices, and
--            registry_audit_logs per CAZKA ERD v0.4 with unique constraints
--            and partial unique index uq_devices_one_active_per_locker.
--
-- Pre-checks (run manually before applying):
--   SELECT current_database(); -- expected: cazka
--   SELECT to_regclass('public.stations'), to_regclass('public.lockers'),
--          to_regclass('public.devices'), to_regclass('public.registry_audit_logs');
-- ============================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS stations (
    id         UUID                     PRIMARY KEY,
    name       VARCHAR(100)             NOT NULL,
    address    TEXT                     NOT NULL,
    status     VARCHAR(20)              NOT NULL DEFAULT 'ACTIVE',
    timezone   VARCHAR(30)              NOT NULL DEFAULT 'Asia/Jakarta',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_stations_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE IF NOT EXISTS lockers (
    id                    UUID                     PRIMARY KEY,
    station_id            UUID                     NOT NULL,
    label                 VARCHAR(50)              NOT NULL,
    status                VARCHAR(20)              NOT NULL DEFAULT 'ACTIVE',
    out_of_service_reason TEXT,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_lockers_station FOREIGN KEY (station_id) REFERENCES stations (id),
    CONSTRAINT uq_lockers_station_label UNIQUE (station_id, label),
    CONSTRAINT ck_lockers_status CHECK (status IN ('ACTIVE', 'OUT_OF_SERVICE'))
);

CREATE INDEX IF NOT EXISTS idx_lockers_station_id ON lockers (station_id);

CREATE TABLE IF NOT EXISTS devices (
    id                  UUID                     PRIMARY KEY,
    locker_id           UUID                     NOT NULL,
    status              VARCHAR(20)              NOT NULL DEFAULT 'ACTIVE',
    aws_thing_name      VARCHAR(128)             NOT NULL,
    aws_certificate_id  VARCHAR(128)             NOT NULL,
    aws_certificate_arn VARCHAR(255)             NOT NULL,
    aws_iot_policy_name VARCHAR(128)             NOT NULL,
    activated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    revoked_at          TIMESTAMP WITH TIME ZONE,
    revoked_reason      VARCHAR(50),
    CONSTRAINT fk_devices_locker FOREIGN KEY (locker_id) REFERENCES lockers (id),
    CONSTRAINT uq_devices_aws_thing_name UNIQUE (aws_thing_name),
    CONSTRAINT uq_devices_aws_certificate_id UNIQUE (aws_certificate_id),
    CONSTRAINT uq_devices_aws_certificate_arn UNIQUE (aws_certificate_arn),
    CONSTRAINT ck_devices_status CHECK (status IN ('ACTIVE', 'REVOKED')),
    CONSTRAINT ck_devices_revoked_reason CHECK (
        revoked_reason IS NULL
        OR revoked_reason IN ('REPLACED_BROKEN', 'LOST_OR_STOLEN', 'SECRET_KEY_MISSED')
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_devices_one_active_per_locker
    ON devices (locker_id)
    WHERE status = 'ACTIVE';

CREATE INDEX IF NOT EXISTS idx_devices_locker_id ON devices (locker_id);

CREATE TABLE IF NOT EXISTS registry_audit_logs (
    id            UUID                     PRIMARY KEY,
    actor_user_id UUID                     NOT NULL,
    action        VARCHAR(50)              NOT NULL,
    target_type   VARCHAR(20)              NOT NULL,
    target_id     UUID                     NOT NULL,
    old_value     TEXT,
    new_value     TEXT,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_registry_audit_target_type CHECK (target_type IN ('STATION', 'LOCKER', 'DEVICE'))
);

CREATE INDEX IF NOT EXISTS idx_registry_audit_logs_created_at
    ON registry_audit_logs (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_registry_audit_logs_target_type
    ON registry_audit_logs (target_type, created_at DESC);

COMMIT;

-- ============================================================================
-- Post-check validation queries:
--   SELECT table_name FROM information_schema.tables
--    WHERE table_schema = 'public'
--      AND table_name IN ('stations', 'lockers', 'devices', 'registry_audit_logs');
--
-- Rollback / Recovery Note (only if no operational data exists):
--   BEGIN;
--   DROP TABLE IF EXISTS registry_audit_logs;
--   DROP TABLE IF EXISTS devices;
--   DROP TABLE IF EXISTS lockers;
--   DROP TABLE IF EXISTS stations;
--   COMMIT;
-- ============================================================================
