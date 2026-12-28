# Architecture Decision Records (ADR)

重要な設計判断の背景・採用理由・トレードオフを簡潔に記録するディレクトリです。

## 一覧

| No. | タイトル | ステータス | 日付 |
| --- | --- | --- | --- |
| [0001](./0001-redis-session-and-spa-csrf.md) | 同一オリジン Redis セッション認証と SPA CSRF 保護の採用 | Accepted | 2026-12-27 |
| [0002](./0002-soft-delete-with-partial-unique-indexes.md) | 論理削除と部分ユニークインデックスの組み合わせ採用 | Accepted | 2026-12-27 |
| [0003](./0003-invite-email-bulk-import.md) | 一括インポートの招待メール方式への移行 | Accepted | 2026-12-27 |

## ADR テンプレート

新規 ADR を追加する際は、`NNNN-short-kebab-title.md` として以下の形式で作成してください。

```markdown
# NNNN. タイトル

- **Status**: Proposed | Accepted | Superseded by NNNN
- **Date**: YYYY-MM-DD

## Context
判断が必要になった背景・課題・制約。

## Decision
採用した方針と主な設計。

## Alternatives Considered
検討したが採用しなかった選択肢と理由。

## Consequences
この判断によるメリット・デメリット・運用上の注意点。
```
