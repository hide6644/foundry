# foundry

Spring Boot 4 + React (Vite / TypeScript) + PostgreSQL + Redis + Mailpit で構築された、ユーザー管理・認証基盤のモノレポ Web アプリケーションです。

## 主な機能

- **認証・セキュリティ**
  - 同一オリジンセッション認証（Spring Session Data Redis、`HttpOnly; SameSite=Lax`）+ SPA CSRF 保護（`XSRF-TOKEN` / `X-XSRF-TOKEN`）
  - Persistent Remember-Me（`persistent_logins` 永続化・トークンローテーション・ログアウト時は現在セッションの系列のみ削除）
  - Redis カウンター + DB `locked_until` による時限アカウントロック（5回連続失敗でデフォルト15分ロック・期限経過で自動解除）
  - パスワード・入力ポリシー（最小10文字デフォルト・弱パスワード拒否・デフォルト無期限、ユーザー名 `3〜32` 文字 `[a-zA-Z0-9._-]`、メール最大 255 文字）
  - 仮登録メール認証（SHA-256 ハッシュ保存の URL-safe ワンタイムトークン・有効期限・単回利用）
  - パスワード回復（ユーザー列挙防止）・トークンリセット・認証済みパスワード変更
  - 非同期メール送信（`@Async` + `AFTER_COMMIT`、DB ロールバック時は非送信・リトライ上限付き）
- **セルフサービス**
  - 自己プロフィール編集（楽観ロック `409 Conflict` 対応・セッション即時同期）
- **管理者機能 (`ROLE_ADMIN`)**
  - 管理ダッシュボードサマリー（`GET /api/admin/summary`：総ユーザー数・有効・無効・ロック中・オンライン数）
  - ユーザー一覧・検索（`username` / `email` 部分一致 AND）・ページング・表示件数切替（`5 / 10 / 20 / 50`）・列ヘッダーソート・行アクション（編集/削除）・確認モーダル
  - 論理削除（`deleted_at` + 部分ユニークインデックスにより削除後の同一ユーザー名/メール再登録が可能）および `POST /api/admin/users/bulk-delete`（自己削除時はセッション・Remember-Me 即時失効）
  - ユーザー新規登録（確認メール送信）・詳細編集・ロック解除
  - CSV / Excel (`.xlsx`) / XML 一括インポート（4列形式・パスワード列不要・エクスポートと対称・2行目起点の部分成功・エラー一覧表示・XXE 遮断・サンプルダウンロード）
    - 取込ユーザーは無効状態（`enabled = false`）とランダム仮ハッシュで保存し、初回パスワード設定用の招待メールを非同期送信
  - CSV / Excel (`.xlsx`) / XML 一括エクスポート（`StreamingResponseBody` / `SXSSFWorkbook` / StAX によるストリーミング出力・検索条件引き継ぎ・パスワードハッシュ非出力）
  - アクティブユーザー一覧（Redis 管理・重複排除）
  - ロール選択肢の Redis キャッシュ（TTL 5分自動更新）
- **共通**
  - 日本語 / 英語（`ja` / `en`）双方向切替（`i18next` + `Accept-Language` ヘッダー）
  - OpenAPI (`/v3/api-docs`) からの TypeScript 型・API クライアント自動生成
  - `React.lazy` + `Suspense` によるルート単位コード分割 & チャンク最適化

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
├── .github/workflows/ci.yml   # GitHub Actions CI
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
- Node.js LTS / pnpm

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

# Frontend 型チェック・単体テスト・ビルド
cd frontend && pnpm exec tsc --noEmit && pnpm test && pnpm build

# Playwright E2E テスト（Backend・Frontend・Docker 起動状態で実行）
cd frontend && pnpm exec playwright test
```

## 環境変数

`.env.example` を参照してください。本番環境向け `application.yml` にはシークレットのデフォルト値を持たせていません。

| 変数名 | 既定値（ローカル例） | 用途 |
| --- | --- | --- |
| `POSTGRES_DB` | `foundry` | PostgreSQL DB 名 |
| `POSTGRES_USER` | `foundry` | PostgreSQL ユーザー名 |
| `POSTGRES_PASSWORD` | `foundry` | PostgreSQL パスワード |
| `POSTGRES_PORT` | `5432` | PostgreSQL ポート |
| `REDIS_PORT` | `6379` | Redis ポート |
| `MAILPIT_SMTP_PORT` | `1025` | SMTP ポート |
| `MAILPIT_UI_PORT` | `8025` | Mailpit Web UI ポート |
| `SERVER_PORT` | `8080` | Backend HTTP ポート |
| `SPRINGDOC_ENABLED` | `true`（`prod`: `false`） | OpenAPI (`/v3/api-docs`)・Swagger UI の有効化 |
| `COOKIE_SECURE` | `false`（`prod`: `true`） | セッション Cookie の `Secure` 属性 |
| `LOG_STRUCTURED_FORMAT` | （未設定、`prod`: `ecs`） | コンソール構造化ログ形式（`ecs` / `logstash` / `gelf` / 空文字で無効） |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | リバースプロキシ配下の `X-Forwarded-*` ヘッダー処理方式 |
| `APP_PORT` | `8080` | `compose.prod.yaml` の Nginx 公開ポート |
| `APP_FRONTEND_BASE_URL` | `http://localhost:5173`（`prod` 例: `https://app.example.com`） | メール内リンクの公開ベース URL |
| `APP_REMEMBER_ME_KEY` | `local-dev-change-me` | Remember-Me 署名キー（本番では必須・強固な値を設定） |
| `APP_PASSWORD_MIN_LENGTH` | `10` | パスワード最小文字数 |
| `APP_LOCKOUT_DURATION` | `PT15M` | 時限ロックアウト期間（ISO-8601 Duration） |
| `APP_CREDENTIALS_EXPIRED_DAYS` | `0` | パスワード有効期限日数（`0` = 無期限） |
| `APP_MAIL_MAX_ATTEMPTS` | `3` | 非同期メール送信の最大試行回数 |
| `APP_MAIL_RETRY_DELAY` | `PT1S` | 非同期メール送信リトライ間隔（ISO-8601 Duration） |
| `APP_BOOTSTRAP_ADMIN_USERNAME` | （未設定） | 本番初回管理者ユーザー名（指定時のみ作成） |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | （未設定） | 本番初回管理者パスワード（指定時のみ作成） |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | `admin@foundry.local` | 本番初回管理者メールアドレス |

## ライセンス

[Apache License 2.0](./LICENSE)
