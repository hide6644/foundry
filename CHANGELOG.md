# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-29

Initial stable release of `foundry`, a full-stack user management and authentication platform built with Spring Boot 4 + React 19.

### Added
- **Authentication & Security**
  - Same-origin Redis-backed Spring Session (`HttpOnly; SameSite=Lax`) with SPA CSRF protection (`XSRF-TOKEN` / `X-XSRF-TOKEN`).
  - Persistent Remember-Me (`persistent_logins`) with token rotation and series-scoped logout.
  - Redis-backed login failure counter and timed account lockout (`locked_until`, default 5 attempts / 15m).
  - Password policy (default min 10 chars, weak-password rejection, optional expiry) and allowlist username validation (`^[a-zA-Z0-9._-]{3,32}$`).
  - SHA-256 hashed, single-use, expiring URL-safe tokens for signup verification, password reset, and user invitations.
  - Asynchronous email delivery (`@Async` + `AFTER_COMMIT`) via FreeMarker with configurable retry limits.
- **Self-Service**
  - Profile editing with optimistic locking (`409 Conflict`) and immediate session synchronization via `SessionAuthHelper`.
  - Authenticated password change separated strictly from token-based password reset.
- **Admin Features (`ROLE_ADMIN`)**
  - Admin summary dashboard (`GET /api/admin/summary`) and active users monitoring backed by Redis.
  - User CRUD, search (LIKE wildcard escaped), server-side sorting/paging (1-indexed), soft delete (`deleted_at` + partial unique indexes), and `POST /api/admin/users/bulk-delete`.
  - Symmetric 4-column (`username`, `firstName`, `lastName`, `email`) CSV / Excel (`.xlsx`) / XML bulk import (partial success, XXE disabled, invite-email activation) and streaming export (`StreamingResponseBody` / `SXSSFWorkbook` / StAX, password hashes excluded).
  - Role options cached in Redis (5m TTL with DB fallback).
- **Frontend & Internationalization**
  - React 19 + Vite 8 (Rolldown) + TypeScript (`strict`) + Tailwind CSS 4 SPA with route-level `React.lazy` code splitting.
  - OpenAPI-generated TypeScript API client (`openapi-typescript` + `openapi-fetch`) with zero hand-written request/response types.
  - TanStack Query v5, TanStack Table v9 (tree-shakable `tableFeatures`), React Hook Form + Zod v4, and bidirectional `ja` / `en` switching via `Accept-Language`.
- **Architecture, Documentation & Quality Gates**
  - Public documentation: `README.md`, `DEVELOPMENT.md`, `docs/architecture.md`, `docs/adr/`, and `AGENTS.md`.
  - Shared foundation utilities (`BaseSoftDeletableEntity`, `PageRequestHelper`, `PagedResponse.from`, `SpecificationUtils`, `SessionAuthHelper`, `Modal`, `FormField`, `ConflictAlert`, `DataTable`, `useListQueryParams`).
  - Build info exposed via Spring Boot Actuator (`/actuator/info`).
  - Automated quality gates: ArchUnit (`ArchitectureTest`), strict `javac` deprecation/`failOnWarning`, ESLint (`--max-warnings 0`), Prettier, Vitest v5 + jsdom 31, Testcontainers (PostgreSQL 19 + Redis 8), GreenMail, Playwright E2E, Dependabot, Trivy JAR scanning, and OpenAPI schema drift detection in GitHub Actions CI.

### Infrastructure & Stack
- **Backend**: Java 25, Spring Boot 4.2.1, Spring Security 7.2.1, Flyway 12.11.0, springdoc-openapi 3.3.1, Apache POI 6.0.1, JUnit 6.1.3.
- **Frontend**: Node.js 24, pnpm 12, React 19.3.1, Vite 8.4.6, TypeScript 6.0.3, Zod 4.6.7, TanStack Table 9.3.8, Vitest 5.1.2.
- **Data / Dev Infra**: PostgreSQL 19, Redis 8 (`redis:8-alpine`), Mailpit.
