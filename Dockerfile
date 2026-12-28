# syntax=docker/dockerfile:1

# --- ビルドステージ: Mavenで実行可能jarを作る ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# 依存だけ先に取得してレイヤーキャッシュを効かせる
COPY pom.xml mvnw ./
COPY .mvn .mvn
RUN ./mvnw -B -q dependency:go-offline

COPY src src
RUN ./mvnw -B -q package -DskipTests

# --- 実行ステージ: JREだけの軽量イメージ ---
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# rootで動かさない
RUN useradd --system --no-create-home appuser
COPY --from=build /app/target/*.jar app.jar
USER appuser

# Cloud RunがPORT環境変数でポートを指定する（application.ymlの server.port=${PORT:8080}）
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
