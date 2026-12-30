# Project Instructions (foundry)

## References
- 開発規約・新機能追加フロー・設計ルール・セキュリティチェックリストは `DEVELOPMENT.md` を正とする。
- 現行のシステム構成・ER 図・認証/招待フロー・画面/API 概要は `docs/architecture.md` を参照する。
- 重要な設計判断の背景・トレードオフは `docs/adr/` を参照する。
- `docs/spec/` と `docs/blog/` は `.gitignore` 対象の非公開ディレクトリのため、公開ドキュメント（`README.md`, `DEVELOPMENT.md`, `docs/architecture.md`, `docs/adr/`）からリンクしないこと。また、非公開仕様書内の管理 ID（`MIG-*`, `REF-*`, `SPEC-*` 等）をコード・コメント・テスト・公開ドキュメントへ記載しないこと。

## Architecture Rules
- Monorepo: `backend/` (Spring Boot 4, Java 25, Maven, base package `dev.foundry`, DB `foundry`), `frontend/` (Vite 8, React 19, TypeScript strict, pnpm).
- Same-origin auth: Redis-backed Spring Session (`HttpOnly; SameSite=Lax`) + SPA CSRF (`XSRF-TOKEN` / `X-XSRF-TOKEN`) + persistent Remember-Me (`persistent_logins`).
- Auth/session mutations (login, signup-verify, profile/self-update, logout/self-delete) MUST go through `SessionAuthHelper` so `SecurityContextRepository` and `ActiveUserTracker` stay in sync.
- Never return HTML redirects from `/api/**`; return structured JSON errors (`ErrorResponse`: `400`, `401`, `403`, `404`, `409`, `500`).
- Separate DTOs strictly (e.g., PasswordReset vs PasswordChange, SelfProfile vs AdminUserUpdate) and never expose `@Entity` types in `@RestController` signatures (enforced by ArchUnit `ArchitectureTest`).
- Business entities extend `BaseAuditEntity` / `BaseSoftDeletableEntity` using UTC `Instant`, soft delete (`deleted_at`) + partial unique indexes (`WHERE deleted_at IS NULL`), and `@Version` optimistic locking.
- Reuse shared foundation utilities (`PageRequestHelper`, `PagedResponse.from`, `SpecificationUtils`, `SessionAuthHelper` on backend; `Modal`, `FormField`, `ConflictAlert`, `DataTable`, `useListQueryParams`, `download.ts` on frontend). Avoid premature abstraction (Rule of Three).
- Security invariants: never export `password` hashes or raw tokens (CSV/Excel/XML/logs), block XXE in XML parsers, escape LIKE wildcards (`\`, `%`, `_`), reject empty/blank tokens, and store only SHA-256 hashed URL-safe random tokens with expiry and `used_at`.
- Do NOT hand-write API request/response TypeScript types in `frontend/`. Regenerate `src/api/generated/schema.d.ts` from OpenAPI after backend API changes.
- Keep zero Java deprecation / compiler warnings (`showDeprecation=true`, `failOnWarning=true`), zero unused/redundant/wildcard Java imports (Checkstyle `validate` gate), zero ESLint warnings (`--max-warnings 0`), Prettier compliance, and no `window.confirm` / `window.alert`.

## Commands
- Infra: `docker compose up -d --wait`
- Backend compile & Checkstyle check: `cd backend && mvn clean test-compile -Dmaven.compiler.showDeprecation=true -Dmaven.compiler.failOnWarning=true`
- Backend test (incl. ArchUnit): `cd backend && mvn test`
- Backend run (local): `cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=local`
- Frontend API types: `cd frontend && pnpm run generate:api`
- Frontend check/build: `cd frontend && pnpm run lint && pnpm run format:check && pnpm exec tsc --noEmit && pnpm test && pnpm build`
- Frontend format: `cd frontend && pnpm run format`
- E2E: `cd frontend && pnpm exec playwright test`

## Workflow
- Implement changes in small, verifiable steps (or one phase at a time when following a roadmap). Run the relevant tests, lint, and build checks after changes and report results.
- All secrets must come from environment variables with safe local-dev defaults only in `application-local.yml`.
- Keep a single source of truth for defaults and docs: define defaults in app/image configs (`application*.yml`, `Dockerfile`) and pass optional env vars through in `compose*.yaml` without duplicating defaults; keep architecture details in `docs/architecture.md`, conventions in `DEVELOPMENT.md`, and quickstart/env overview in `README.md`.
- Before reporting completion or committing, review the full `git diff` to eliminate redundant configs/directives, duplicated doc details, wrong file/key references, and `.gitignore` gaps for local secret files.
