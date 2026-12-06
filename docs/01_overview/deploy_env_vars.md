# デプロイ環境変数一覧

`deploy/.env` に設定する項目です。`deploy/scripts/deploy.sh` が読み込み、Helm の values に変換して渡します。手順は [k3s デプロイ手順](k3s_deploy.md) を参照してください。

| 変数名 | 説明 | 必須 |
|--------|------|------|
| `VALUES_FILE` | 使用する values ファイル（例: `values-home.yaml`） | ✅ |
| `IMAGE_TAG` | デプロイするイメージタグ（リリースバージョン。`current` で稼働中のタグを維持） | ✅ |
| `DB_ENABLED` | クラスタ内 DB を使うか（`false` で外部 DB に接続） | ✅ |
| `EXTERNAL_DB_HOST` / `EXTERNAL_DB_USERNAME` | 外部 DB のホスト名・ユーザー名（Supabase は Session pooler の値） | `DB_ENABLED=false` 時 |
| `DB_PASSWORD` | DB パスワード | ✅ |
| `JWT_SECRET` | JWTシークレットキー（32文字以上推奨） | ✅ |
| `RESEND_API_KEY` | Resend APIキー | ✅ |
| `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` | AWS Location Service の認証情報 | ✅ |
| `CLOUDFLARED_TOKEN` | Cloudflare Tunnel のトークン | ✅ |
| `SLACK_WEBHOOK_URL` | フィードバック・特典情報報告の通知先 | - |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` / `ADMIN_EMAIL` | 起動時に作成・上書きする管理者（3つすべて設定した場合のみ） | - |
| `DB_BACKUP_ENABLED` | R2 への日次バックアップを有効にするか | - |
| `R2_ENDPOINT` / `R2_ACCESS_KEY_ID` / `R2_SECRET_ACCESS_KEY` | Cloudflare R2 の接続情報 | バックアップ有効時 |
