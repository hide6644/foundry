# 開発ガイドライン（DEVELOPMENT.md）

本ドキュメントは、`foundry` に新しい業務機能を追加する際の標準手順・設計規約・セキュリティ基準をまとめた公開ガイドラインです。

- 現行アーキテクチャ・ER 図・認証/画面/API 概要: [docs/architecture.md](./docs/architecture.md)
- 重要な設計判断の背景（ADR）: [docs/adr/README.md](./docs/adr/README.md)
- AI エージェント向けルール要約: [AGENTS.md](./AGENTS.md)

---

## 1. アーキテクチャ & パッケージ拡張方針

モノレポ構成を採用しています。

- **`backend/`**: Java 25 / Maven / Spring Boot 4 / Spring Security 7 / PostgreSQL 19 / Redis 8（ベースパッケージ `dev.foundry`）
- **`frontend/`**: Vite 8 / React 19 / TypeScript (`strict`) / Tailwind CSS 4 / pnpm

### パッケージ拡張方針
現状はレイヤー単位（`controller/`, `service/`, `dto/`, `domain/`, `repository/`）の構成です。業務機能が 5〜10 モジュール以上に増える段階では、見通しを保つために **共通基盤（`common/`）＋ 機能単位（`user/`, `order/`, ...）** への段階移行を推奨します。

- `dev.foundry.common.*`: セキュリティ・例外・メール・設定・共通 Web/IO ユーティリティ
- `dev.foundry.<feature>.*`: 当該業務の Controller / Service / DTO / Entity / Repository

---

## 2. 新機能追加の標準フロー

新機能は原則として以下の順で実装します。

1. **DB マイグレーション**: `backend/src/main/resources/db/migration/V{n}__<summary>.sql` を追加する（適用済みマイグレーションは原則改変しない）。
2. **Domain / Repository**: Entity（`BaseAuditEntity` / `BaseSoftDeletableEntity` 継承・必要に応じ `deleted_at` と `@Version`）および Repository を作成する。
3. **Service / DTO / Controller**: リクエスト・レスポンス DTO を目的別に分離して実装し、Controller に認可（`@PreAuthorize`）と OpenAPI アノテーションを付与する。
4. **Backend テスト & OpenAPI 出力**: `cd backend && mvn test` を実行し、`backend/target/openapi.json` を最新化する。
5. **Frontend API 型生成**: `cd frontend && pnpm run generate:api` で `src/api/generated/schema.d.ts` を再生成する。
6. **Frontend 実装**: `frontend/src/features/<domain>/` に画面を追加し、`en.json` / `ja.json` の翻訳キーを同期、`AppRoutes.tsx` に `React.lazy` でルート登録する。
7. **Frontend テスト & E2E**: 単体テスト（Vitest）と必要に応じた Playwright E2E を追加し、型チェック・テスト・ビルドを通す。

---

## 3. 設計規約（Backend）

### REST API
- ページングは **1-indexed**（`page`, `size`, `sort`）で統一し、`size` の上限はサーバー側で制御する（最大 100 件）。
- `/api/**` からは HTML リダイレクトを返さず、構造化 JSON（`ErrorResponse`：`code`, `message`, `fieldErrors`）と適切な HTTP ステータス（`400`, `401`, `403`, `404`, `409`, `500`）を返す。
- JSON ボディを伴う一括削除はプロキシ/WAF 互換のため `POST ... /bulk-delete` を使用する。

### DTO 厳格分離
- `@Entity` を Controller の引数や戻り値に直接使わない。
- 権限・用途の異なる更新 DTO を統合しない（例：自己プロフィール更新と管理者ユーザー更新、パスワードリセットと認証済みパスワード変更）。

### DB・日時・削除・楽観ロック
- 業務テーブルの日時は DB / API ともに **UTC（`TIMESTAMPTZ` / `Instant`）** に統一する。
- 削除は原則 **論理削除（`deleted_at TIMESTAMPTZ`）** とし、一意制約は `WHERE deleted_at IS NULL` の部分ユニークインデックス（`LOWER(...)`）で定義する。有効データの検索・認証・一意性チェックには必ず `deleted_at IS NULL` を含める。
- 更新系 API は `@Version` による楽観ロックを行い、競合時は `409 Conflict`（`OPTIMISTIC_LOCK_CONFLICT`）を返す。

### 認証・セッション
- 認証は同一オリジン Redis バックの Spring Session（`HttpOnly; SameSite=Lax`）＋ SPA CSRF（`XSRF-TOKEN` / `X-XSRF-TOKEN`）。
- カスタムログイン・本登録検証・プロフィール更新・ログアウト・自己削除など認証/セッション情報を更新する処理では、`SecurityContextRepository` と `ActiveUserTracker` の同期を保つため必ず `SessionAuthHelper` を経由する。
- Remember-Me は `persistent_logins` による永続化とトークンローテーションを使用し、ログアウト時は現在セッションの系列のみ削除する。
- アカウントロックは `locked_until` による時限ロックを基本とする（永久ロックは管理者操作のみ）。

### メール送信・非同期処理
- FreeMarker テンプレートの描画と多言語解決はリクエストスレッドで同期実行し、SMTP 送信のみ `@Async` ＋ `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` で非同期実行する。
- DB トランザクションロールバック時はメールを送らず、送信失敗時は上限回数までリトライしてログ記録する。

### キャッシュ
- 単一 JVM のメモリに可変キャッシュを持たせず、TTL 付きの Redis キャッシュ（障害時は DB フォールバック）を使用する。

### リソース管理・警告
- `StreamingResponseBody` に渡される `OutputStream` は呼び出し元が閉じるため、`StreamUtils.nonClosing(outputStream)` でラップしてラッパーの writer を `try-with-resources` でクローズする。
- 非推奨 API 警告ゼロを維持する。
- Checkstyle（`maven-checkstyle-plugin`、`backend/config/checkstyle/checkstyle.xml`）により、`src/main/java` および `src/test/java` の未使用・重複・ワイルドカード import を `validate` フェーズで自動検証する。

---

## 4. 設計規約（Frontend）

- **API 型**: `src/api/generated/schema.d.ts` は自動生成物。リクエスト/レスポンス型を手書きせず、`pnpm run generate:api` で同期する。
- **フォーム**: React Hook Form + Zod を使用し、サーバー側 `fieldErrors` は `applyApiFieldErrors` でフィールドへマッピングする。
- **ダイアログ**: `window.confirm` / `window.alert` は使用せず、`ConfirmDialog` 等のアクセシブルなカスタムモーダルを使用する。
- **パフォーマンス**: 画面ルートは `React.lazy` + `Suspense` でコード分割し、本番ビルドの個別 JS チャンクが `500 kB` 未満になるよう維持する。
- **多言語対応**: `src/i18n/en.json` と `src/i18n/ja.json` のキー構造を常に一致させる。言語切替は `Accept-Language` ヘッダーと永続設定で行い、URL に `?locale=` を付与しない。

---

## 5. セキュリティチェックリスト

新機能・PR レビュー時は最低限以下を確認する。

- [ ] LIKE 検索で `\`, `%`, `_` をエスケープしていること
- [ ] XML パーサで DTD / 外部エンティティ（XXE）が無効化されていること
- [ ] パスワードハッシュや生トークンを API レスポンス・CSV/Excel/XML 出力・ログに一切出力していないこと
- [ ] 確認/リセット/招待トークンは空文字・空白を拒否し、SHA-256 ハッシュ・有効期限・`used_at` で単回利用管理していること
- [ ] すべての管理 API に `@PreAuthorize`（および URL 認可）が設定されていること
- [ ] シークレット・初期管理者資格情報は環境変数経由とし、ローカル用既定値は `application-local.yml` のみに限定していること
- [ ] 本番環境では `SPRINGDOC_ENABLED=false` を設定し、OpenAPI / Swagger UI の公開を制御していること
- [ ] `frontend/nginx/default.conf.template` で `add_header` を追加した `location` ブロックには `include /etc/nginx/snippets/security-headers.conf;` を忘れないこと
- [ ] `frontend/nginx/default.conf.template` の `client_max_body_size` と Backend の `spring.servlet.multipart.max-request-size` を整合させていること

---

## 6. 共通化ポリシー（Rule of Three）

- **1 機能しかないものは無理に抽象化しない。** 2〜3 機能で同じパターンが現れたタイミングで共通化する。
- 既存の共通基盤は新規実装で再利用する：
  - Backend: `BaseAuditEntity`, `BaseSoftDeletableEntity`, `PageRequestHelper`, `PagedResponse.from`, `SpecificationUtils`, `SessionAuthHelper`
  - Frontend: `Modal`, `FormField`, `ConflictAlert`, `DataTable`, `LocalizedNameFields`, `buttonVariants`, `apiFetch`, `queryKeys`, `useListQueryParams`, `download.ts`
- たとえば CSV / Excel / XML のストリーミング入出力基盤は、別マスタでも同様の入出力要件が発生した際に `TabularExportColumn<T>` 等へ汎用化する。

---

## 7. 検証コマンド

```bash
# Backend Checkstyle（import 検証）・非推奨警告チェック付きコンパイル（警告エラー扱い）
cd backend && mvn clean test-compile -Dmaven.compiler.showDeprecation=true -Dmaven.compiler.failOnWarning=true

# Backend 全テスト（Testcontainers PostgreSQL/Redis + GreenMail + ArchUnit）
cd backend && mvn test

# Frontend OpenAPI 型同期・lint・フォーマット確認・型チェック・単体テスト・ビルド
cd frontend && pnpm run generate:api && pnpm run lint && pnpm run format:check && pnpm exec tsc --noEmit && pnpm test && pnpm build

# Frontend 自動フォーマット
cd frontend && pnpm run format

# Playwright E2E テスト（Docker + Backend local + Frontend dev server 起動状態で実行）
cd frontend && pnpm exec playwright test
```
