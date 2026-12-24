# kondate-app

冷蔵庫の写真を送るとAIがレシピ候補と不足材料を提案する、夫婦向け献立アプリのバックエンドAPI。
ログインなし・DBなし・ステートレスで、写真も解析結果も保存しない。

- 技術構成：Spring Boot 4 / Java 21。フロントはまずシンプルな静的ページ1枚（React等は後で判断）
- ブラウザで http://localhost:8080/ を開くと静的ページが表示される（写真選択→レシピ候補→買い物リスト→LINE共有）
- 実装済みAPIの確認は Swagger UI（http://localhost:8080/swagger-ui.html）

## API

| メソッド | パス | 内容 |
| --- | --- | --- |
| POST | `/api/analyses` | 冷蔵庫写真（multipart、フィールド名 `image`）→ 材料とレシピ候補2〜3件を返す |
| GET | `/health` | ヘルスチェック。`{"status":"ok"}` を返す |

解析は `RecipeAnalysisService` インターフェースに分離してあり、現在はモック実装
（`MockRecipeAnalysisService`、固定の結果を返す）。AI実接続は次フェーズで、
`app.analysis.provider` プロパティで実装を切り替える想定。

## 中身

- `src/main/java/com/tomoyuki/kondate_app/controller/AnalysisController.java` — 解析API。空ファイル・画像以外は400
- `src/main/java/com/tomoyuki/kondate_app/service/` — 解析サービスのインターフェースとモック実装
- `src/main/java/com/tomoyuki/kondate_app/dto/` — 解析結果のレスポンス型
- `src/main/java/com/tomoyuki/kondate_app/controller/HealthController.java` — `GET /health`
- `src/main/java/com/tomoyuki/kondate_app/config/SecurityConfig.java` — ログインなしMVPの最小設定
- `src/main/resources/application.yml` — アップロード上限と解析プロバイダ設定
- `docker-compose.yml` — 旧設計（献立登録・履歴）用のPostgreSQL。現MVPでは未使用

## 起動確認

DBは不要。そのまま起動できる。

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
