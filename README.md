
# kondate-app

夫婦で「今晩なに食べる？」を決めるための献立アプリのバックエンドAPI。
登録した料理と食べた履歴から、「最近食べてない順」で今晩の献立を提案する。

- 技術構成：Spring Boot 4 / Java 21 / PostgreSQL 16 / Docker（クライアントは Flutter を想定）
- API設計：`openapi-kondate.yaml`、実装済みAPIの確認は Swagger UI（http://localhost:8080/swagger-ui.html）

## 中身

- `docker-compose.yml` — PostgreSQL 16（DB名 `kondate_app`、ユーザー `app`、healthcheck付き）
- `src/main/resources/application.yml` — 上記DBへの接続設定＋springdoc設定
- `src/main/java/com/tomoyuki/kondate_app/controller/HealthController.java` — `GET /health` で `{"status":"ok"}` を返す
- `src/main/java/com/tomoyuki/kondate_app/config/SecurityConfig.java` — `/health` と Swagger UI だけ認証なしで通す最小設定

## なぜ SecurityConfig が要るか

Spring Initializr で Spring Security を入れると、デフォルトでは全エンドポイントが
認証必須になり、`GET /health` がログイン画面へリダイレクトされて起動確認で詰まる。
この設定を入れておけば `/health` と `/swagger-ui.html` はそのまま開ける。
JWT 本体の実装は W3 以降で、このファイルに足していく。

## 起動確認

```bash
docker compose up -d
docker compose ps        # db が healthy になればOK
./mvnw spring-boot:run   # 別ターミナルで
curl http://localhost:8080/health   # {"status":"ok"} が返ればW2の土台完成
```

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
