-- Income Tax Calculator: database schema
-- Matches the live taxdb on MySQL 8.0 (old_regime and new_regime taken from SHOW CREATE TABLE on 2026-12-14).
--
-- The app connects to jdbc:mysql://localhost:3306/taxdb and uses one table per regime:
--   old_regime  <- "Old" regime records
--   new_regime  <- "New" regime records
-- Both tables have the same shape. The code relies on these columns:
--   id     read with rs.getInt("id") and cast to (int) for delete/update; auto-generated on insert
--   name   setString / getString
--   income setDouble / getDouble
--   tax    setDouble / getDouble (the UI formats it to 2 decimals)
--
-- Safe to re-run: nothing is dropped and existing data is kept.
-- Run with:  mysql -u root -p < schema.sql

CREATE DATABASE IF NOT EXISTS taxdb
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE taxdb;

CREATE TABLE IF NOT EXISTS old_regime (
    id      INT          NOT NULL AUTO_INCREMENT,
    name    VARCHAR(255) NOT NULL,
    income  DOUBLE       NOT NULL,
    tax     DOUBLE       NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS new_regime (
    id      INT          NOT NULL AUTO_INCREMENT,
    name    VARCHAR(255) NOT NULL,
    income  DOUBLE       NOT NULL,
    tax     DOUBLE       NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Income & ITR page: one row per saved person. The profile column holds the flags and every
-- amount as JSON (see incometax.db.ProfileJson), so adding a new income field needs no schema change.
CREATE TABLE IF NOT EXISTS income_profile (
    id          INT          NOT NULL AUTO_INCREMENT,
    name        VARCHAR(255) NOT NULL,
    profile     JSON         NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
