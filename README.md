# foundry

Spring Boot 4 + React (Vite / TypeScript) + PostgreSQL + Redis + Mailpit で構築された、ユーザー管理・認証基盤のモノレポ Web アプリケーションです。

## 主な機能

- **認証・セキュリティ**
  - 同一オリジンセッション認証（Spring Session Data Redis、`HttpOnly; SameSite=Lax`）+ SPA CSRF 保護（`XSRF-TOKEN` / `X-XSRF-TOKEN`）
  - Remember-Me、Redis ベースのアカウントロックアウト（5回連続失敗でロック）
  - 仮登録メール認証（SHA-256 ハッシュ保存の URL-safe ワンタイムトークン・有効期限・単回利用）
  - パスワード回復（ユーザー列挙防止）・トークンリセット・認証済みパスワード変更
- **セルフサービス**
  - 自己プロフィール編集（楽観ロック `409 Conflict` 対応・セッション即時同期）
- **管理者機能 (`ROLE_ADMIN`)**
  - ユーザー一覧・検索（`username` / `email` 部分一致 AND）・ページング・一括削除（自己削除時はセッション即時失効）
  - ユーザー新規登録（確認メール送信）・詳細編集・ロック解除
  - CSV / Excel (`.xlsx`) / XML 一括インポート（2行目起点の部分成功・エラー一覧表示・XXE 遮断）
  - CSV / Excel (`.xlsx`) / XML 一括エクスポート（パスワードハッシュ非出力）
  - アクティブユーザー一覧（Redis 管理・重複排除）
  - マスタ選択肢キャッシュ再読込 (`POST /api/admin/reload`)
- **共通**
  - 日本語 / 英語（`ja` / `en`）双方向切替（`i18next` + `Accept-Language` ヘッダー）
  - OpenAPI (`/v3/api-docs`) からの TypeScript 型・API クライアント自動生成

## 技術スタック

| レイヤー | 技術 |
| --- | --- |
| Backend | Java 25, Maven, Spring Boot 4.0.6, Spring Security 7, Spring Data JPA, Spring Session Data Redis, Flyway 11, springdoc-openapi 3, FreeMarker, OpenCSV, Apache POI, Jackson 3 XML |
| Frontend | Node.js, pnpm, React 19, Vite 6, TypeScript (`strict`), Tailwind CSS 4, React Router, TanStack Query v5, TanStack Table v8, React Hook Form, Zod, i18next, `openapi-typescript`, `openapi-fetch` |
| Infra | PostgreSQL 17, Redis 7, Mailpit |
| Test | JUnit 5, Testcontainers 2, GreenMail, Vitest, React Testing Library, Playwright |

## ディレクトリ構成

```text
foundry/
├── .github/workflows/ci.yml   # GitHub Actions CI
├── compose.yaml               # PostgreSQL / Redis / Mailpit
├── .env.example               # 環境変数テンプレート
├── backend/                   # Spring Boot REST API (dev.foundry)
└── frontend/                  # Vite + React + TypeScript SPA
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

Flyway の `V2__seed.sql` で以下の初期アカウントが投入されます。本番運用時は必ず変更・無効化してください。

| ロール | ユーザー名 | パスワード |
| --- | --- | --- |
| `ROLE_ADMIN` | `administrator` | `administrator` |
| `ROLE_USER` | `normaluser` | `normaluser` |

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
| `APP_REMEMBER_ME_KEY` | `local-dev-change-me` | Remember-Me 署名キー（本番では必須・強固な値を設定） |

## ライセンス

[Apache License 2.0](./LICENSE)
