# アーキテクチャ・現行仕様概要

本ドキュメントは、`foundry` の現行実装に基づくシステム構成・データモデル・認証/認可・API/画面ルート・一括ファイル入出力の概要をまとめたものです。  
API の詳細なリクエスト／レスポンススキーマは OpenAPI（`/v3/api-docs` / `frontend/src/api/generated/schema.d.ts`）、DB スキーマ詳細は Flyway マイグレーション（`backend/src/main/resources/db/migration/`）を正とします。

---

## 1. システム全体構成

同一オリジン構成のモノレポ（`backend/` + `frontend/` + `compose.yaml`）です。ローカル開発では Vite の `server.proxy` で `/api` と `/v3/api-docs` を Backend へ転送し、本番構成（`compose.prod.yaml`）では非 root の Nginx コンテナ（`frontend/Dockerfile` + `frontend/nginx/`）が静的ビルド成果物（`/`）を配信しつつ `/api/` を Spring Boot API コンテナ（`backend/Dockerfile`、`prod` プロファイル）へ転送します。

```mermaid
flowchart LR
    Browser["Browser (React 19 SPA)"] --> Proxy["Nginx Reverse Proxy / Vite Dev Proxy (Same-Origin)"]
    Proxy -->|"/ (static)"| SPA["React 19 + Vite 8 + TypeScript"]
    Proxy -->|"/api/**"| Backend["Spring Boot 4 REST API (dev.foundry)"]
    Backend --> PG[("PostgreSQL 19")]
    Backend --> Redis[("Redis 8")]
    Backend --> SMTP["SMTP Server / Mailpit"]
```

### 本番コンテナ・リバースプロキシ構成
- **Backend（`backend/Dockerfile`）**: `maven:3.9-eclipse-temurin-25` でビルド後に `java -Djarmode=tools -jar target/app.jar extract` で依存ライブラリとアプリ JAR を分離抽出し、`eclipse-temurin:25-jre` 上で非 root ユーザー `foundry` として実行します。`HEALTHCHECK` は `/actuator/health/readiness` を参照します。
- **Frontend / Proxy（`frontend/Dockerfile`, `frontend/nginx/`）**: `node:24-alpine` + `pnpm@12` でビルドした静的成果物を `nginxinc/nginx-unprivileged:stable-alpine` へ配置します。
  - **セキュリティヘッダ**（`frontend/nginx/security-headers.conf`）: `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, `Content-Security-Policy`, および `X-Forwarded-Proto: https` / HTTPS 接続時のみ有効な条件付き `Strict-Transport-Security` を付与します（`add_header` 定義のある全 `location` で明示的に `include`）。
  - **プロキシ設定**（`frontend/nginx/default.conf.template`）: `NGINX_ENVSUBST_FILTER=^BACKEND_UPSTREAM$` で `${BACKEND_UPSTREAM}` のみ置換し、`/api/` では `X-Forwarded-*` 転送・`proxy_buffering off`（ストリーミングエクスポート対応）・`client_max_body_size 26m`・重複防止の `proxy_hide_header`（`X-Frame-Options` / `X-Content-Type-Options` / `Strict-Transport-Security`）を適用します。`/v3/api-docs` および `/actuator/**` はプロキシ対象外（内部専用）です。
  - **ヘルスチェック**: `/nginx-health` で `200 ok` を返します。
- **Spring Boot 本番運用設定（`application.yml` / `application-prod.yml`）**: Graceful Shutdown（`30s`）、`server.forward-headers-strategy: framework`、Actuator Liveness / Readiness Probe 公開、および `prod` プロファイルでの `COOKIE_SECURE=true`・`SPRINGDOC_ENABLED=false`・ECS JSON 構造化ログ（`LOG_STRUCTURED_FORMAT=ecs`）を標準としています。

---

## 2. データモデル（ER 図・永続化設計）

Flyway マイグレーション（`V1`〜`V5`）でスキーマを管理し、Hibernate は `ddl-auto: validate` で整合性を検証します。

```mermaid
erDiagram
    app_user ||--o{ user_role : "has"
    role ||--o{ user_role : "assigned to"
    app_user ||--o{ auth_token : "issues"

    app_user {
        bigint id PK
        varchar_32 username "partial UK (active, lower)"
        varchar_80 password
        varchar_64 first_name
        varchar_64 last_name "NULL"
        varchar_255 email "partial UK (active, lower)"
        boolean account_enabled
        boolean account_locked
        timestamptz locked_until "NULL"
        timestamptz account_expired_date "NULL"
        timestamptz credentials_expired_date "NULL"
        timestamptz deleted_at "NULL (soft delete)"
        bigint version "optimistic lock"
        varchar_32 create_user "NULL"
        timestamptz create_date "NULL"
        varchar_32 update_user "NULL"
        timestamptz update_date "NULL"
    }

    role {
        varchar_64 name PK
        varchar_64 description
    }

    user_role {
        bigint user_id PK,FK
        varchar_64 role_name PK,FK
    }

    auth_token {
        bigint id PK
        bigint user_id FK
        varchar_32 token_type "SIGNUP | PASSWORD_RESET"
        varchar_64 token_hash UK "SHA-256"
        timestamptz expires_at
        timestamptz used_at "NULL"
        timestamptz created_at
    }

    persistent_logins {
        varchar_64 series PK
        varchar_64 username
        varchar_64 token
        timestamptz last_used
    }
```

### 主な永続化規約
- **日時**: DB（`TIMESTAMPTZ`）・API（`Instant`）ともに UTC で統一。
- **論理削除と一意制約**: `deleted_at TIMESTAMPTZ` による論理削除を採用し、`LOWER(username)` および `LOWER(email)` に `WHERE deleted_at IS NULL` の部分ユニークインデックスを定義しています（削除後の同一値での再登録が可能）。
- **楽観ロック**: `version` 列（`@Version`）で更新競合を検出し、競合時は `409 Conflict`（`OPTIMISTIC_LOCK_CONFLICT`）を返します。
- **シード分離**: 通常マイグレーション（`V2__seed.sql`）はロールマスタ（`ROLE_ADMIN` / `ROLE_USER`）のみ投入します。開発用アカウントは `local` / `test` プロファイル専用の `backend/src/main/resources/db/seed-local/R__local_seed_users.sql` で投入し、本番では環境変数（`APP_BOOTSTRAP_ADMIN_USERNAME` / `APP_BOOTSTRAP_ADMIN_PASSWORD`）指定時のみ初回管理者を作成します。

### Redis の用途

| 用途 | 仕様 |
| --- | --- |
| Spring Session（`spring:session:*`） | 認証セッションの分散共有（タイムアウト `60m`） |
| ログイン失敗カウンター | アカウント単位で連続失敗回数を記録（上限 `5` 回・TTL `30m`） |
| アクティブユーザー追跡 | セッション単位で Hash 管理し、`username` で重複排除して一覧返却 |
| ロール選択肢キャッシュ | TTL `5m` のキャッシュ（障害時は DB へフォールバック） |

---

## 3. 認証・認可・セキュリティ設計

### 権限区分
- **Guest（未認証）**: ログイン・仮登録・公開トークン検証/リセット。
- **Public Token**: `SIGNUP` / `PASSWORD_RESET` のワンタイムトークンを検証する公開エンドポイント。
- **`ROLE_USER`（認証済み）**: トップ画面、自己プロフィール編集、パスワード変更。
- **`ROLE_ADMIN`（管理者）**: 管理サマリー、アクティブユーザー一覧、ユーザー CRUD、一括削除、一括インポート／エクスポート（URL 認可および `@PreAuthorize("hasAuthority('ROLE_ADMIN')")` の二層で保護）。

### セッション・CSRF・Remember-Me
- **同一オリジンセッション**: Redis バックの Spring Session（Cookie 属性: `HttpOnly; SameSite=Lax`、本番は `COOKIE_SECURE=true`）。
- **SPA CSRF 保護**: `CookieCsrfTokenRepository` により `XSRF-TOKEN` Cookie を発行し、状態変更リクエストでは `X-XSRF-TOKEN` ヘッダーで検証します。
- **セッション同期**: カスタムログイン・仮登録検証・自己プロフィール更新・ログアウト・自己削除では `SessionAuthHelper` 経由で `SecurityContextRepository` とアクティブユーザー情報を同期します。
- **Persistent Remember-Me**: `persistent_logins` テーブルで永続管理（既定 `14日` / `1209600` 秒）。トークンローテーションを行い、ログアウト時は現在セッションの系列のみ削除します。

### アカウント保護・入力ポリシー
- **時限ロックアウト**: 連続 5 回ログイン失敗で `locked_until` に 15 分（`PT15M`）を設定し、期限経過後に自動解除されます。
- **パスワードポリシー**: 最小 `10` 文字（デフォルト）＋弱パスワード拒否。有効期限はデフォルト無期限（`APP_CREDENTIALS_EXPIRED_DAYS=0`）。
- **ユーザー名制約**: `^[a-zA-Z0-9._-]{3,32}$`。

### ワンタイムトークン・非同期メール送信
- **トークン設計**: `SecureRandom` 32 バイトの Base64URL 生トークンをメールリンクで送付し、DB（`auth_token`）には **SHA-256 ハッシュのみ**保存します。既定有効期限 `24時間`（`PT24H`）、`used_at` で単回利用管理し、空文字・空白トークンは拒否します。
- **非同期メール**: FreeMarker テンプレート描画と多言語解決はリクエストスレッドで行い、SMTP 送信のみ `@Async` + `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` で実行します（ロールバック時は非送信、既定最大試行 `3` 回・間隔 `PT1S`）。

---

## 4. REST API エンドポイント概要

詳細なスキーマは OpenAPI（`/v3/api-docs` / Swagger UI）を参照してください。`/api/**` では HTML リダイレクトを返さず、エラー時は JSON `ErrorResponse`（`code`, `message`, `fieldErrors`）と適切な HTTP ステータス（`400`, `401`, `403`, `404`, `409`, `500`）を返します。

| 区分 | 権限 | メソッド / パス | 概要 |
| --- | --- | --- | --- |
| ヘルスチェック | 公開 | `GET /api/health` | アプリ稼働確認 |
| Actuator（内部用） | 公開 | `GET /actuator/health/liveness`, `GET /actuator/health/readiness`, `GET /actuator/info` | コンテナ Probe・ビルド情報（`compose.prod.yaml` では Nginx 非公開） |
| 認証 | 公開 | `GET /api/auth/csrf` | CSRF トークン Cookie 発行 |
| 認証 | 公開 | `POST /api/auth/login` | JSON ログイン |
| 認証 | 認証済 | `POST /api/auth/logout` | ログアウト・現在 Remember-Me 系列削除 |
| 認証 | 認証済 | `GET /api/auth/me` | ログイン中ユーザー情報取得 |
| 認証 | 公開 | `POST /api/auth/signup` | 仮登録・確認メール送信 |
| 認証 | 公開 | `POST /api/auth/signup/verify` | 本登録検証・自動ログイン |
| 認証 | 公開 | `POST /api/auth/password-recovery` | パスワード回復メール送信（ユーザー列挙防止） |
| 認証 | 公開 | `GET /api/auth/password-reset/validate` | リセット/招待トークン事前検証 |
| 認証 | 公開 | `POST /api/auth/password-reset` | トークンによるパスワード設定・有効化 |
| セルフサービス | 認証済 | `PUT /api/me` | 自己プロフィール更新（楽観ロック対応） |
| セルフサービス | 認証済 | `PUT /api/me/password` | 認証済みパスワード変更 |
| 管理システム | `ROLE_ADMIN` | `GET /api/admin/summary` | 管理ダッシュボード集計 |
| 管理システム | `ROLE_ADMIN` | `GET /api/admin/active-users` | オンラインユーザー一覧 |
| 管理システム | `ROLE_ADMIN` | `GET /api/admin/roles` | ロール選択肢一覧 |
| ユーザー管理 | `ROLE_ADMIN` | `GET /api/admin/users` | 一覧・検索・ソート・ページング（1-indexed） |
| ユーザー管理 | `ROLE_ADMIN` | `POST /api/admin/users` | 新規ユーザー作成（確認メール送信） |
| ユーザー管理 | `ROLE_ADMIN` | `GET /api/admin/users/{id}` | ユーザー詳細取得 |
| ユーザー管理 | `ROLE_ADMIN` | `PUT /api/admin/users/{id}` | ユーザー更新・ロック解除（楽観ロック対応） |
| ユーザー管理 | `ROLE_ADMIN` | `POST /api/admin/users/bulk-delete` | 一括論理削除（自己削除時は即時失効） |
| 一括入出力 | `ROLE_ADMIN` | `POST /api/admin/users/import` | CSV / Excel / XML 一括インポート |
| 一括入出力 | `ROLE_ADMIN` | `GET /api/admin/users/export` | CSV / Excel / XML ストリーミング出力 |

---

## 5. SPA ルート構成

`frontend/src/routes/AppRoutes.tsx` にてルート単位の `React.lazy` + `Suspense` コード分割を行っています。

| ガード | パス | 画面 |
| --- | --- | --- |
| `GuestRoute` | `/login`, `/signup` | ログイン、仮登録 |
| 公開トークン | `/signup/verify`, `/password-reset` | 本登録検証、パスワードリセット/初回設定 |
| `ProtectedRoute` | `/`, `/profile`, `/profile/password` | トップ、自己プロフィール編集、パスワード変更 |
| `AdminRoute` | `/admin`, `/admin/active-users`, `/admin/master` | 管理ダッシュボード、アクティブユーザー、マスタ管理トップ |
| `AdminRoute` | `/admin/master/users`, `/admin/master/users/new`, `/admin/master/users/:id`, `/admin/master/users/import` | ユーザー一覧、新規作成、詳細編集、一括インポート |
| エラー | `/403`, `/404`, `/500`, `*` | 権限不足・未検出・サーバーエラー |

---

## 6. 一括ファイル入出力仕様

- **対応形式**: CSV、Excel（`.xlsx`）、XML。
- **対称 4 列レイアウト**: インポート・エクスポートともに **`username`, `firstName`, `lastName`, `email`** の 4 列構成（パスワード列なし）。
- **インポート**: ファイルサイズ上限 `2MB`（マルチパートリクエスト上限 `26MB`）。2 行目起点で部分成功方式とし、行単位エラーを一覧で返却します。取込ユーザーは `enabled = false` とランダム仮ハッシュで保存し、初回パスワード設定用の招待メール（`PASSWORD_RESET` トークン）を非同期送信します。XML パーサは DTD / 外部エンティティ（XXE）を無効化しています。
- **エクスポート**: `StreamingResponseBody` + `SXSSFWorkbook` + StAX によるストリーミング出力。一覧画面の `username` / `email` 検索条件を引き継ぎ、パスワードハッシュや生トークンは構造的に出力されません。

---

## 7. 関連ドキュメント

- [README.md](../README.md) — プロジェクト概要・クイックスタート・環境変数
- [DEVELOPMENT.md](../DEVELOPMENT.md) — 開発規約・新機能追加手順・セキュリティチェックリスト
- [docs/adr/README.md](./adr/README.md) — 重要な設計判断の背景（ADR）
- [AGENTS.md](../AGENTS.md) — AI コーディングエージェント向けルール要約
