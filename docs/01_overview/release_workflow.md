# リリースワークフロー

## ブランチ戦略

```
main     ──● Release v1.0.0 ──────────────────────── Release v1.1.0 ──
              ↑ merge commit                               ↑ merge commit
develop  ──●──●──●──●──●──●──●──●──●──●──●──●──●──●──●──●──
             #1  #2  #3 ...                                #N
```

| ブランチ | 環境 | 役割 |
|---------|------|------|
| `main` | 本番 | リリース済みコードのみ。`Release vX.Y.Z` PR のマージコミットとタグが並ぶ |
| `develop` | 検証 | 開発の主軸。feature/bugfix ブランチのマージ先。常に `main` より前にある |
| `feature/*` | ローカル | 機能開発用。`develop` から切って `develop` へ PR を出す |
| `bugfix/*` | ローカル | バグ修正用。`develop` から切って `develop` へ PR を出す |

---

## バージョン番号ルール

[セマンティックバージョニング](https://semver.org/lang/ja/) に従う。

```
vX.Y.Z
 │ │ └─ パッチ：バグ修正・軽微な改善
 │ └─── マイナー：後方互換の機能追加
 └───── メジャー：破壊的変更・大規模リニューアル
```

| 種別 | バージョン例 | リリース区分 |
|-----|------------|------------|
| メジャー | `v1.0.0` → `v2.0.0` | **正式リリース**（X が変わる） |
| マイナー | `v1.0.0` → `v1.1.0` | **暫定リリース**（Y が変わる） |
| パッチ | `v1.0.0` → `v1.0.1` | **暫定リリース**（Z が変わる） |

---

## 日常の開発フロー

```bash
# 1. develop から作業ブランチを作成
git checkout develop
git pull origin develop
git checkout -b feature/xxx   # または bugfix/xxx

# 2. 開発・コミット
git commit -m "○○機能の実装"

# 3. develop へ PR を出す（GitHub上）
#    → レビュー・承認後にマージ
```

---

## リリース手順

### 1. develop → main へ PR を作成

GitHub 上で `develop` → `main` の PR を作成する。

- タイトルは必ず `Release vX.Y.Z` の形式にする（例: `Release v1.1.0`）
- リリースの実行はこのタイトルで判定する。形式が異なるとリリースされない、または失敗する

### 2. Create a merge commit でマージ

PR のマージ方法は **"Create a merge commit"** を選択する。

- `main` と `develop` の履歴が分岐しないようにするため、Squash and merge は使わない

### 3. GitHub Actions が自動実行（手動作業不要）

`main` 向け PR のマージをトリガーに `.github/workflows/release.yml` が自動で以下を実行する。

```
main 向け PR のマージ（タイトル: Release vX.Y.Z）
  │
  └─ [release job]
       ├─ バージョン番号を抽出（"Release v1.1.0" → "v1.1.0"）
       ├─ git tag vX.Y.Z を作成・プッシュ
       └─ GitHub Release を作成（PR タイトルから変更履歴を自動生成）
  │
  ├─ [publish job]（publish-images.yml）
  │    └─ front / back / otp イメージを vX.Y.Z タグで GHCR へ push
  │
  └─ [deploy job]（deploy-k3s.yml）
       └─ self-hosted runner で k3s へデプロイ
```

- フォークからの PR ではリリースしない
- ラベル `リリースノート除外` が付いた PR は変更履歴から除外される
- GitHub Actions の画面から手動実行（`workflow_dispatch`）も可能。入力したバージョン（例: `v1.1.0`）でタグと Release を作成し、イメージのビルドとデプロイも行う

### 4. main の変更を develop へ取り込む

`main` に `develop` にないコミットがある場合（Dependabot のセキュリティ更新など）は、次のリリース PR の前に `main` → `develop` の PR を作成して取り込む。

### 手順まとめ

```
develop ──●──●──●──●──●
                        ↓ PR "Release v1.1.0" (Create a merge commit) ← 手動
main    ──────────── Release v1.1.0
                        │
                        ├─ tag v1.1.0        ← 自動（GitHub Actions）
                        ├─ GitHub Release    ← 自動（GitHub Actions）
                        └─ k3s へデプロイ    ← 自動（GitHub Actions）

develop ──●──●──●──●──●──次の開発へ（main にだけあるコミットは PR で取り込む ← 手動）
```

---

## GitHub Tags と GitHub Releases

| 機能 | 実体 | 作成タイミング |
|------|------|--------------|
| **Tag** | Git の参照ポインタ | 正式・暫定リリースともに自動作成 |
| **Release** | Tag に説明・変更履歴を付加した GitHub 機能 | 正式・暫定リリースともに自動作成 |

GitHub Release の変更履歴は、マージされた PR のタイトルから自動生成される。
正式・暫定リリースの区別はバージョン番号（X が変わるか否か）で表現し、Release 自体は毎回作成する。

---

## CI/CD の動作まとめ

| イベント | 実行されるワークフロー |
|---------|----------------------|
| feature・bugfix → develop の PR | ビルド・テスト |
| develop へのマージ後 push（`docs/`・`apps/front/`・`apps/back/` 配下の変更時） | ビルド・テスト + GitHub Pages デプロイ（設計書・Storybook・Javadoc・OpenAPI） |
| develop → main の PR（リリース PR） | ビルド・テスト |
| main 向け PR のマージ（タイトルが `Release v*`） | タグ作成・GitHub Release 作成・コンテナイメージのビルド・k3s へのデプロイ |
| release.yml の手動実行（workflow_dispatch） | 入力したバージョンでタグ作成・GitHub Release 作成・コンテナイメージのビルド・k3s へのデプロイ |

### ビルド・テスト / Pages デプロイの構成

| ワークフロー | トリガー | 内容 |
|------------|---------|------|
| `pull-request-review.yml` | develop / main 向けの PR | `review-precheck.yml` で変更箇所を判定し、該当するビルドのみ実行 |
| `push-review.yml` | develop への push（`docs/`・`apps/front/`・`apps/back/` 配下の変更時）、手動 | 変更箇所に応じてビルド・テストし、`deploy-pages.yml` で GitHub Pages を更新 |
| `review-precheck.yml` | 呼び出し専用（`workflow_call`） | `apps/front`・`apps/front/src/components`・`apps/back`・`docs` の変更有無を出力 |
| `build-frontend.yml` | 呼び出し専用 | フロントエンドの lint・ビルド・テスト・Storybook ビルド |
| `build-backend.yml` | 呼び出し専用 | バックエンドのコンパイル・テスト・Javadoc 生成 |
| `build-document.yml` | 呼び出し専用 | Docsify ドキュメントの Pages アーティファクト作成（`is-deploy: true` 指定時のみデプロイ。PR 時はデプロイしない） |
| `deploy-pages.yml` | 呼び出し専用 | 設計書・Storybook・Javadoc・OpenAPI をまとめて GitHub Pages へデプロイ |

### その他のワークフロー

| ワークフロー | トリガー | 内容 |
|------------|---------|------|
| `codeql.yml` | main / develop への push・PR、毎週月曜 9:00 JST | CodeQL による静的解析（actions / java-kotlin / javascript-typescript / python） |
| `gtfs-auto-update.yml` | 毎週月曜 2:00 JST、手動 | GTFS データの有効期限チェック・OTP グラフのビルド・OTP イメージの push と k3s への反映・更新 PR 作成・Slack 通知（[k3s デプロイ手順](k3s_deploy.md) 参照） |
| `otp-ci.yml` / `build-otp.yml` | `docker-compose.yml`・`config/otp/` 配下の変更時 | OTP の動作確認・グラフビルド |
| `dependabot-auto-merge.yml` | Dependabot の PR 作成・更新時 | パッチ・マイナー更新は自動マージ、メジャー更新は「要レビュー」ラベルを付与 |
| `auto-label-pr.yml` | PR 作成時 | PR へのラベル自動付与 |
| `auto-delete-branch.yml` | PR クローズ時 | マージ済みブランチの削除 |
| `auto-close-issue.yml` | develop への PR マージ時 | PR 本文に `Closes #番号` と書かれた Issue のクローズ |
| `publish-images.yml` | release.yml から呼び出し、手動 | front / back / otp イメージをリリースバージョンのタグで GHCR へ push。詳細は [k3s デプロイ手順](k3s_deploy.md) |
| `deploy-k3s.yml` | release.yml・gtfs-auto-update.yml から呼び出し、手動 | k3s サーバー上の self-hosted runner で `deploy.sh` を実行してデプロイ |
| `helm-lint.yml` | Helm チャート・デプロイスクリプト・`config/database/` 変更時の PR | Helm の lint / template |

### `.github/` 配下のその他の設定

| ファイル | 内容 |
|---------|------|
| `dependabot.yml` | Dependabot による依存関係の自動更新設定 |
| `labels.yml` | リポジトリで使うラベルの定義（作成・更新は `gh label` で手動管理） |
| `PULL_REQUEST_TEMPLATE.md` | PR 作成時のテンプレート |
| `copilot-instructions.md` | GitHub Copilot 向けのコーディング指示 |
