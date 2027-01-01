# kondate-app

冷蔵庫の写真を送るとAIがレシピ候補と不足材料を提案する、夫婦向け献立アプリのバックエンドAPI。
今晩の候補に加えて、食材ロスを極力無くす1週間分の夜ご飯献立（傷みやすい食材から使う順番、
食材の使い回し、買い足し最小化）も提案できる。
ログインなし・DBなし・ステートレスで、写真も解析結果も保存しない。

- 技術構成：Spring Boot 4 / Java 21。フロントはまずシンプルな静的ページ1枚（React等は後で判断）
- ブラウザで http://localhost:8080/ を開くと静的ページが表示される（写真選択→レシピ候補→買い物リスト→LINE共有）
- レシピ候補ごとにクックパッド／Googleの検索リンクを表示する（正確な分量・手順はリンク先で確認）
- 実装済みAPIの確認は Swagger UI（http://localhost:8080/swagger-ui.html）

## API

| メソッド | パス | 内容 |
| --- | --- | --- |
| POST | `/api/analyses` | 冷蔵庫写真（multipart、フィールド名 `image`、複数枚可・最大5枚）→ 材料とレシピ候補2〜3件を返す |
| POST | `/api/analyses/weekly` | 冷蔵庫写真（同上）→ 1週間分（7日分）の夜ご飯献立と、週分の不足材料をまとめた買い物リストを返す。簡易キー・回数制限は写真解析と同じ枠 |
| POST | `/api/ingredients/extract` | 材料欄のコピーテキスト（JSON `{"text": "..."}`）→ 分量を落とした材料名リストを返す。買い物リストの貼り付け欄が使う |
| GET | `/health` | ヘルスチェック。`{"status":"ok"}` を返す |

解析は `RecipeAnalysisService` インターフェースに分離してあり、
`app.analysis.provider`（環境変数 `ANALYSIS_PROVIDER`）で切り替える。

- `mock`（デフォルト）：`MockRecipeAnalysisService` が固定の結果を返す。キー不要。
  材料抽出もモック（行分割＋分量らしい行を落とす簡易ルール）
- `gemini`：`GeminiRecipeAnalysisService` が Gemini API で冷蔵庫写真を実際に解析する。
  材料抽出も Gemini のテキスト解析で材料名だけを取り出す（貼り付け欄。
  抽出に失敗した場合は画面側で1行ずつそのまま追加するフォールバックあり）

## Gemini実接続の試し方

1. Google AI Studio（https://aistudio.google.com/apikey）でAPIキーを取得する
2. `.env` ファイルを作ってキーとproviderを書く（キーはコードに書かない。
   `.env` はGitに入らない）

```bash
cp .env.example .env
# .env を編集: GEMINI_API_KEY=<取得したキー> / ANALYSIS_PROVIDER=gemini
./mvnw spring-boot:run
```

環境変数を直接 `export` する方式でも可。`.env` が無くても起動できる
（その場合はモック・認証なし）。

3. ブラウザで http://localhost:8080/ を開き、冷蔵庫の写真を選んで提案してもらう

- モデルは `app.gemini.model`（環境変数 `GEMINI_MODEL`、デフォルト `gemini-3.5-flash-lite`）。
  モデル名が変わったらここで差し替える
- `GEMINI_API_KEY` 未設定のまま `gemini` にすると、解析時にエラーが返る
- Geminiが混雑（503）やレート制限（429）を返したときは、写真解析・材料抽出とも
  指数バックオフ（既定1秒→2秒→4秒）で最大3回まで自動で再試行する
  （環境変数 `GEMINI_RETRY_MAX_RETRIES` / `GEMINI_RETRY_INITIAL_BACKOFF_MS` で変更可）。
  それ以外のエラーや、再試行しても駄目な場合は502を返す
- モックに戻すときは `.env` の `ANALYSIS_PROVIDER=mock` にするだけ

## API保護（簡易キーと回数制限）

公開するときは、環境変数 `APP_KEY` に任意の文字列を設定する。
設定した場合のみ `POST /api/analyses`、`POST /api/analyses/weekly`、`POST /api/ingredients/extract` に
`X-App-Key` ヘッダーが必須になり、
不一致は401を返す。未設定なら認証なし（ローカル開発用）。

`.env`（または環境変数）の `APP_KEY=<自分で決めた文字列>` に設定する。

- 静的ページは初回に URL の `?key=...` を読み取ってブラウザの
  localStorage に保存し、URLからは即座に消す。以降は localStorage の値を
  `X-App-Key` ヘッダーで送るので、夫婦で共有するURLは
  `https://<公開URL>/?key=<APP_KEYの値>` の形にし、初回だけそのURLで
  開けば次回からは `?key=` なしのURLで使える（ブラウザのデータを消すと
  再度 `?key=` 付きURLで開き直す必要がある）。URLにキーを残し続けると
  解析リクエストの referer 等、サーバーログにキーが残るためこの形にしている。
  ただし初回アクセス時のリクエストURL自体はログに残り得るので、キーが
  漏れた疑いがある場合は `APP_KEY` を変更して再デプロイする
- 回数制限：IP単位で1日あたり、写真解析は `ANALYSIS_DAILY_LIMIT` 回（デフォルト20）まで。
  材料抽出はテキストのみで軽いため別枠で `INGREDIENT_EXTRACT_DAILY_LIMIT` 回
  （デフォルト50）までで、写真解析の上限には数えない。
  どちらも超過は429。カウンタはインメモリで再起動時にリセットされる

## Cloud Runへのデプロイ

夫婦で使う公開先はGoogle Cloud Run（使った分だけ課金、min-instances 0で
アイドル時はほぼ無料。代わりに久しぶりのアクセスは起動待ちが数秒ある）。
`Dockerfile`（マルチステージ）でビルドし、ポートはCloud Runが渡す
`PORT` 環境変数を読む（`application.yml` の `server.port=${PORT:8080}`）。
`.env` はイメージに入らない（`.dockerignore` で除外）。設定はすべて
Cloud Runの環境変数で渡す。

前提：Google Cloudプロジェクト（課金有効化済み）と `gcloud` CLI。

```bash
gcloud auth login
gcloud config set project <プロジェクトID>
gcloud services enable run.googleapis.com cloudbuild.googleapis.com artifactregistry.googleapis.com
```

デプロイ（プロジェクト直下で実行。`--source .` でCloud Buildが
`Dockerfile` をビルドする）：

```bash
gcloud run deploy kondate-app \
  --source . \
  --region asia-northeast1 \
  --allow-unauthenticated \
  --min-instances 0 \
  --set-env-vars ANALYSIS_PROVIDER=gemini,GEMINI_API_KEY=<GeminiのAPIキー>,APP_KEY=<自分で決めた合言葉>
```

- `--allow-unauthenticated` はURLを知っていれば誰でも開ける設定。
  解析API自体は `APP_KEY`（簡易キー）で守るので、公開時は必ず設定する
- 共有URLは `https://<デプロイ後に表示されるURL>/?key=<APP_KEYの値>`。
  初回にこのURLで開くとキーがブラウザに保存されURLから消えるので、
  以降は `?key=` なしのURLをブックマークして入力なしで使える
- 動作確認は `curl https://<公開URL>/health`
- コードを更新したら同じ `gcloud run deploy` を再実行する。
  ただし `--set-env-vars` は環境変数を丸ごと置き換えるので、
  2回目以降は3つとも書くか、変更分だけ `--update-env-vars` を使う
- APIキーをコマンドに直接書くとシェル履歴に残る。気になる場合は
  Secret Managerに登録して `--set-secrets GEMINI_API_KEY=<シークレット名>:latest`
  で渡す形に切り替える

## 中身

- `src/main/java/com/tomoyuki/kondate_app/controller/AnalysisController.java` — 解析API。空ファイル・画像以外は400
- `src/main/java/com/tomoyuki/kondate_app/service/` — 解析サービスのインターフェース、モック実装、Gemini実接続実装
- `src/main/java/com/tomoyuki/kondate_app/dto/` — 解析結果のレスポンス型
- `src/main/java/com/tomoyuki/kondate_app/controller/HealthController.java` — `GET /health`
- `src/main/java/com/tomoyuki/kondate_app/config/SecurityConfig.java` — ログインなしMVPの最小設定
- `src/main/java/com/tomoyuki/kondate_app/security/` — 簡易キー（X-App-Key）とIP単位の日次回数制限
- `src/main/resources/application.yml` — アップロード上限、解析プロバイダ、Gemini設定（キーは環境変数）
- `Dockerfile` / `.dockerignore` — Cloud Runデプロイ用（マルチステージ、`.env` はイメージに入れない）
- `.github/workflows/ci.yml` — CI。mainへのpushとpull_requestでJDK 21（temurin）を使って `./mvnw test` を実行する
- `docker-compose.yml` — 旧設計（献立登録・履歴）用のPostgreSQL。現MVPでは未使用

## 起動確認

DBは不要。そのまま起動できる。設定は `.env`（雛形は `.env.example`）から読む。

```bash
./mvnw test             # テスト
./mvnw spring-boot:run  # 起動（別ターミナルで以下を実行）
curl http://localhost:8080/health
curl -F "image=@fridge.jpg" http://localhost:8080/api/analyses
```

`fridge.jpg` は手元の適当な画像ファイルに置き換える。モックなので中身は問わない。

## コミットメッセージ規約

Conventional Commits に準拠する。形式は `<type>: <要約>`。

- 要約は50字以内、文末に句点（。）を付けない
- 「何をしたか」ではなく「何ができるようになったか」で書く
- `[fix]` のような角括弧や Gitmoji（絵文字）は使わない

| type | 用途 |
| --- | --- |
| feat | 新機能 |
| fix | バグ修正 |
| docs | ドキュメントのみの変更 |
| test | テストの追加・修正 |
| refactor | 動作を変えないコード整理 |
| style | 整形のみ（意味のある変更なし） |
| chore | 設定・雛形・依存などの雑務 |

例：

- `feat: 料理登録APIを追加`
- `fix: /healthが401を返す問題を修正`
