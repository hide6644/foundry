# 0002. 論理削除と部分ユニークインデックスの組み合わせ採用

- **Status**: Accepted
- **Date**: 2026-12-27

## Context
ユーザー削除を単純な物理 `DELETE` にすると、監査証跡（誰がいつ存在したか・更新履歴・関連テーブルの参照整合性）が失われてしまう。一方で、単純に `deleted_at` カラムを追加して既存 UNIQUE 制約を残すと、退職・退会後の同一 `username` / `email` の再登録が不可能になる課題があった。

## Decision
- `app_user` に `deleted_at TIMESTAMPTZ` を追加し、一括削除は **論理削除（`deleted_at` 設定＋`enabled = false`）** とする。
- 既存の `UNIQUE (username)` / `UNIQUE (email)` 制約を廃止し、PostgreSQL の **部分ユニークインデックス（`WHERE deleted_at IS NULL` かつ `LOWER(...)`）** へ置き換える。
- 論理削除と同時に、対象ユーザーの未使用ワンタイムトークン失効・アクティブユーザー追跡解除（自己削除時は即時セッション失効）・Remember-Me トークン削除を実行する。

## Alternatives Considered
- **物理削除**: 監査証跡や将来的な業務テーブル（伝票・申請履歴）との参照整合性が保てなくなるため不採用。
- **Hibernate `@SQLDelete` / `@SQLRestriction` のみ**: 意図しない箇所で削除済み行を扱いたい場合（監査確認や物理削除テスト）に挙動が見えにくくなりやすいため、Repository / Specification 側で明示的に `deleted_at IS NULL` を指定する方針とした。

## Consequences
- **メリット**: 監査履歴と外部キー整合性を維持しながら、削除済みアカウントと同一のユーザー名/メールアドレスでの再登録が可能になる。
- **デメリット / 注意点**: 新規クエリ・Specification・集計処理の実装時に `deleted_at IS NULL` 条件を忘れないよう、共通ユーティリティ（`SpecificationUtils`）およびレビューチェックリストで漏れを防ぐ。
