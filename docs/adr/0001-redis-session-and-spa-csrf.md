# 0001. 同一オリジン Redis セッション認証と SPA CSRF 保護の採用

- **Status**: Accepted
- **Date**: 2026-12-27

## Context
React SPA と Spring Boot REST API の構成において、以下の要件を満たす認証方式を選定する必要があった。
- 管理者によるアカウント削除・ロック・ログアウト時にセッションを即座に失効できること
- オンライン中のアクティブユーザー一覧を複数インスタンス間で共有できること
- XSS による認証トークン窃取リスクを抑えること

## Decision
- 認証方式に **同一オリジン Redis バックの Spring Session（`HttpOnly; SameSite=Lax`）** を採用する。
- CSRF 対策として **SPA 向け `CookieCsrfTokenRepository`（`XSRF-TOKEN` / `X-XSRF-TOKEN`）** を使用する。
- 長期ログイン維持（Remember-Me）には、`persistent_logins` テーブルを用いた **Persistent Remember-Me（トークンローテーション＆系列単位ログアウト）** を使用する。
- カスタム JSON ログインや認証情報更新エンドポイントでは、`SecurityContextRepository.saveContext(...)` を明示的に呼び出す。

## Alternatives Considered
- **JWT（`localStorage` 保存）**: XSS でトークンが抜かれやすく、即時失効やアクティブユーザー管理のために結局サーバー側ブラックリストが必要になるため不採用。
- **ステートレス署名型 Remember-Me（`TokenBasedRememberMeServices`）**: 漏えい時の検知・単一端末失効ができないため不採用とし、永続型（`PersistentTokenBasedRememberMeServices`）を採用した。

## Consequences
- **メリット**: 即時セッション失効、複数インスタンスでのセッション共有、アクティブユーザー追跡が素直に実現できる。`HttpOnly` Cookie により JS からセッション ID に触れられない。
- **デメリット / 注意点**: Redis の稼働が必須となる。カスタム認証フローで `SecurityContextRepository.saveContext(...)` を忘れると次リクエストで未認証扱いになるため、規約とテストで担保する。
