# foundry

Spring Boot 4 + React (Vite / TypeScript) + PostgreSQL + Redis + Mailpit で構築された、ユーザー管理・認証基盤のモノレポ Web アプリケーションです。

## 主な機能

- **認証・セキュリティ**: 同一オリジン Redis セッション + SPA CSRF 保護、永続 Remember-Me、時限アカウントロック、パスワード/入力ポリシー、仮登録メール認証、パスワード回復/リセット/変更、非同期メール送信
- **セルフサービス**: 自己プロフィール編集（楽観ロック対応・セッション即時同期）
- **管理者機能（`ROLE_ADMIN`）**: 管理サマリーダッシュボード、アクティブユーザー一覧、ユーザー CRUD（検索・ソート・ページング・論理削除・一括削除・ロック解除）、CSV / Excel (`.xlsx`) / XML 一括インポート（招待メール方式）・ストリーミングエクスポート（パスワードハッシュ非出力）
- **共通**: 日本語 / 英語（`ja` / `en`）双方向切替、OpenAPI からの TypeScript 型自動生成、ルート単位コード分割

エンドポイント、ER 図、セキュリティパラメータ、ファイル入出力仕様の詳細は [docs/architecture.md](./docs/architecture.md) を参照してください。

## 技術スタック

| レイヤー | 技術 |
| --- | --- |
| Backend | Java 25, Maven, Spring Boot 4.2.1, Spring Security 7, Spring Data JPA, Spring Session Data Redis, Flyway 12, springdoc-openapi 3, FreeMarker, OpenCSV, Apache POI, Jackson 3 XML |
| Frontend | Node.js, pnpm, React 19, Vite 8, TypeScript (`strict`), Tailwind CSS 4, React Router, TanStack Query v5, TanStack Table v9, React Hook Form, Zod, i18next, `openapi-typescript`, `openapi-fetch` |
| Infra | PostgreSQL 19, Redis 8, Mailpit |
| Test | JUnit 6, Testcontainers 2, GreenMail, Vitest, React Testing Library, Playwright |

## ディレクトリ構成

```text
foundry/
├── .github/                   # GitHub Actions CI / Security Scan / Dependabot
├── compose.yaml               # PostgreSQL / Redis / Mailpit（ローカル開発用）
├── compose.prod.yaml          # 本番相当スタック（Nginx proxy + Backend + PostgreSQL + Redis）
├── .env.example               # 環境変数テンプレート（ローカル用）
├── .env.prod.example          # 環境変数テンプレート（本番用）
├── AGENTS.md                  # AI コーディングエージェント向けルール要約
├── DEVELOPMENT.md             # 開発ガイドライン・設計規約
├── docs/
│   ├── architecture.md        # 現行アーキテクチャ・仕様概要
│   └── adr/                   # Architecture Decision Records
├── backend/                   # Spring Boot REST API (dev.foundry) + Dockerfile
└── frontend/                  # Vite + React + TypeScript SPA + Nginx Dockerfile
```

## クイックスタート

### 前提ツール
- Docker / Docker Compose
- Java 25 / Maven
- Node.js 26 (LTS) / pnpm 12

### 1. インフラ起動

```bash
docker compose up -d --wait
```

### 2. Backend 起動（`local` プロファイル）

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. Frontend 起動

```bash
cd frontend
pnpm install
pnpm dev
```

### アクセス URL
- **アプリ画面**: http://localhost:5173/
- **Mailpit（メール確認 UI）**: http://localhost:8025/
- **Swagger UI**: http://localhost:8080/swagger-ui.html

### 初期シードアカウント（開発用）

通常の Flyway マイグレーション（`V2__seed.sql`）はロールマスタ（`ROLE_ADMIN` / `ROLE_USER`）のみを投入します。  
以下の開発用アカウントは `local` / `test` プロファイル専用の `db/seed-local/R__local_seed_users.sql` で投入されます。

| ロール | ユーザー名 | パスワード |
| --- | --- | --- |
| `ROLE_ADMIN` | `administrator` | `administrator` |
| `ROLE_USER` | `normaluser` | `normaluser` |

本番環境では `APP_BOOTSTRAP_ADMIN_USERNAME` / `APP_BOOTSTRAP_ADMIN_PASSWORD`（および任意で `APP_BOOTSTRAP_ADMIN_EMAIL`）を指定した場合のみ、起動時に初回管理者が作成されます。

### 本番相当コンテナ起動（Nginx リバースプロキシ + Backend）

`compose.prod.yaml` では、非 root の Nginx コンテナ（`frontend/Dockerfile`）が `/` で SPA を配信し、`/api/` を Backend コンテナ（`backend/Dockerfile`、`prod` プロファイル）へリバースプロキシします。ホスト側には `proxy` のポート（既定 `8080`）のみ公開されます。

```bash
cp .env.prod.example .env.prod
# .env.prod のシークレット（POSTGRES_PASSWORD / APP_REMEMBER_ME_KEY 等）を編集してから起動
# ※ ローカル HTTP で疎通確認する場合は COOKIE_SECURE=false を設定
docker compose --env-file .env.prod -f compose.prod.yaml up -d --build --wait
```

Nginx のセキュリティヘッダ・プロキシ仕様・`prod` プロファイルの構成詳細は [docs/architecture.md](./docs/architecture.md) を参照してください。

## ドキュメント

- [DEVELOPMENT.md](./DEVELOPMENT.md) — 新機能追加手順・設計規約・セキュリティチェックリスト
- [docs/architecture.md](./docs/architecture.md) — 現行システム構成・ER 図・認証/API/画面/入出力概要
- [docs/adr/README.md](./docs/adr/README.md) — 重要な設計判断の背景（Architecture Decision Records）
- [AGENTS.md](./AGENTS.md) — AI コーディングエージェント向けルール要約
- [CHANGELOG.md](./CHANGELOG.md) — リリース履歴

## 開発・テストコマンド

```bash
# Backend テスト（Testcontainers PostgreSQL/Redis + GreenMail）
cd backend && mvn test

# Frontend OpenAPI 型生成
cd frontend && pnpm run generate:api

# Frontend lint・フォーマット・型チェック・単体テスト・ビルド
cd frontend && pnpm run lint && pnpm run format:check && pnpm exec tsc --noEmit && pnpm test && pnpm build

# Playwright E2E テスト（Backend・Frontend・Docker 起動状態で実行）
cd frontend && pnpm exec playwright test
```

## 環境変数

ローカル用は `.env.example`、本番コンテナ用は `.env.prod.example` を参照してください。本番向け `application.yml` にはシークレットのデフォルト値を持たせていません。

| 変数名 | 既定値（`local` / `prod`） | 用途 |
| --- | --- | --- |
| `POSTGRES_DB` | `foundry` | PostgreSQL DB 名 |
| `POSTGRES_USER` | `foundry`（`local` / `compose*.yaml`、`application.yml` 単体は未設定） | PostgreSQL ユーザー名 |
| `POSTGRES_PASSWORD` | `local`: `foundry` / `prod`: **必須** | PostgreSQL パスワード |
| `POSTGRES_PORT` | `5432` | PostgreSQL ポート |
| `REDIS_HOST` | `localhost`（`compose.prod.yaml`: `redis`） | Redis ホスト |
| `REDIS_PORT` | `6379` | Redis ポート |
| `SPRING_DATA_REDIS_PASSWORD` | （未設定） | Redis 認証パスワード |
| `MAIL_HOST` | `localhost` | SMTP ホスト |
| `MAIL_PORT` | `1025`（`MAILPIT_SMTP_PORT` 未指定時） | SMTP ポート |
| `MAIL_USERNAME` | （未設定） | SMTP 認証ユーザー名 |
| `MAIL_PASSWORD` | （未設定） | SMTP 認証パスワード |
| `APP_MAIL_FROM` | `ADMIN <admin@localhost>` | 送信元メールアドレス |
| `MAILPIT_SMTP_PORT` | `1025` | Mailpit SMTP ポート（ローカル） |
| `MAILPIT_UI_PORT` | `8025` | Mailpit Web UI ポート（ローカル） |
| `SERVER_PORT` | `8080` | Backend HTTP ポート |
| `SPRING_PROFILES_ACTIVE` | `prod`（`compose.prod.yaml`） | 有効化する Spring プロファイル |
| `SPRINGDOC_ENABLED` | `true`（`prod`: `false`） | OpenAPI (`/v3/api-docs`)・Swagger UI の有効化 |
| `COOKIE_SECURE` | `false`（`prod`: `true`） | セッション Cookie の `Secure` 属性 |
| `LOG_STRUCTURED_FORMAT` | （未設定、`prod`: `ecs`） | コンソール構造化ログ形式（`ecs` / `logstash` / `gelf` / 空文字で無効） |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | リバースプロキシ配下の `X-Forwarded-*` ヘッダー処理方式 |
| `APP_PORT` | `8080` | `compose.prod.yaml` の Nginx 公開ポート |
| `APP_NAME` | `Foundry` | メール件名・本文のアプリケーション表示名 |
| `APP_FRONTEND_BASE_URL` | `http://localhost:5173`（`compose.prod.yaml`: `http://localhost:${APP_PORT:-8080}`、`prod` 例: `https://app.example.com`） | メール内リンクの公開ベース URL |
| `APP_REMEMBER_ME_KEY` | `local`: `local-dev-change-me` / `prod`: **必須** | Remember-Me 署名キー（本番では強固な値を設定） |
| `APP_REMEMBER_ME_VALIDITY_SECONDS` | `1209600` | Remember-Me 有効期限秒数（既定 14 日） |
| `APP_LOGIN_FAILURE_LIMIT` | `5` | ログイン連続失敗ロック閾値 |
| `APP_LOGIN_FAILURE_TTL` | `PT30M` | ログイン失敗カウンター保持期間（ISO-8601 Duration） |
| `APP_TOKEN_EXPIRATION` | `PT24H` | ワンタイムトークン有効期限（ISO-8601 Duration） |
| `APP_PASSWORD_MIN_LENGTH` | `10` | パスワード最小文字数 |
| `APP_LOCKOUT_DURATION` | `PT15M` | 時限ロックアウト期間（ISO-8601 Duration） |
| `APP_CREDENTIALS_EXPIRED_DAYS` | `0` | パスワード有効期限日数（`0` = 無期限） |
| `APP_MAIL_MAX_ATTEMPTS` | `3` | 非同期メール送信の最大試行回数 |
| `APP_MAIL_RETRY_DELAY` | `PT1S` | 非同期メール送信リトライ間隔（ISO-8601 Duration） |
| `APP_BOOTSTRAP_ADMIN_USERNAME` | （未設定） | 本番初回管理者ユーザー名（指定時のみ作成） |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | （未設定） | 本番初回管理者パスワード（指定時のみ作成） |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | `admin@foundry.local` | 本番初回管理者メールアドレス |
| `JAVA_OPTS` | `-XX:MaxRAMPercentage=75.0`（`backend/Dockerfile`） | 本番コンテナ JVM オプション |

## ライセンス

[Apache License 2.0](./LICENSE)
