package com.tomoyuki.kondate_app.service;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;
import com.tomoyuki.kondate_app.dto.ImageInput;
import com.tomoyuki.kondate_app.dto.RecipeCandidate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Gemini API（generateContent）で冷蔵庫写真を解析する実接続実装。
 *
 * <p>{@code app.analysis.provider=gemini} のときだけ有効になる。
 * APIキーは環境変数 {@code GEMINI_API_KEY} から読む想定で、コードには含めない。
 * 写真も結果も保存しない（ステートレス）。
 */
@Service
@ConditionalOnProperty(name = "app.analysis.provider", havingValue = "gemini")
public class GeminiRecipeAnalysisService implements RecipeAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(GeminiRecipeAnalysisService.class);

    static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    private static final String PROMPT = """
            あなたは日本の家庭料理に詳しい献立アシスタントです。
            添付された冷蔵庫の中身の写真（冷蔵室・野菜室など複数枚の場合がある）を見て、次のJSONだけを返してください。説明文やコードブロックは付けないでください。

            - detectedIngredients: 全ての写真を合わせて、確実に見える食材だけを挙げる。同じ食材が複数の写真に写っていても1回だけ挙げる。推測で増やさない。日本語の一般的な食材名で書く
            - recipes: その食材で作れる日本の家庭料理の候補を2〜3件
              - title: 料理名
              - description: どんな料理かの短い説明（1文）
              - usedIngredients: detectedIngredients のうち使うもの
              - missingIngredients: 家にないと思われる材料。塩・醤油・砂糖・油・こしょう等の基本調味料は除く
              - steps: 簡単な手順を3〜5ステップ

            写真から食材が読み取れない場合は detectedIngredients を空にし、
            recipes には買い足し前提の簡単な家庭料理を2件入れてください。
            """;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final int maxRetries;
    private final Duration initialBackoff;

    @Autowired
    public GeminiRecipeAnalysisService(
            ObjectMapper objectMapper,
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-3.5-flash-lite}") String model,
            @Value("${app.gemini.timeout-seconds:60}") long timeoutSeconds,
            @Value("${app.gemini.retry.max-retries:3}") int maxRetries,
            @Value("${app.gemini.retry.initial-backoff-ms:1000}") long initialBackoffMs) {
        this(buildRestClient(timeoutSeconds), objectMapper, apiKey, model,
                maxRetries, Duration.ofMillis(initialBackoffMs));
    }

    /** テスト用：RestClientを差し替えて実APIを呼ばずに検証できるようにする。 */
    GeminiRecipeAnalysisService(RestClient restClient, ObjectMapper objectMapper, String apiKey, String model) {
        this(restClient, objectMapper, apiKey, model, 3, Duration.ofSeconds(1));
    }

    /** テスト用：リトライ回数と待機時間も差し替え、待たずに検証できるようにする。 */
    GeminiRecipeAnalysisService(RestClient restClient, ObjectMapper objectMapper, String apiKey,
            String model, int maxRetries, Duration initialBackoff) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
        this.maxRetries = maxRetries;
        this.initialBackoff = initialBackoff;
    }

    private static RestClient buildRestClient(long timeoutSeconds) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        return RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(factory)
                .build();
    }

    @Override
    public AnalysisResponse analyze(List<ImageInput> images) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "GEMINI_API_KEY が設定されていません。環境変数を設定して再起動してください");
        }
        String responseBody = GeminiRetry.execute(() -> {
            return restClient.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(buildRequest(images))
                    .retrieve()
                    .body(String.class);
        }, maxRetries, initialBackoff,
                "AI解析に失敗しました。時間をおいて再試行してください", log);
        return parseResponse(responseBody);
    }

    private Map<String, Object> buildRequest(List<ImageInput> images) {
        // parts の先頭にプロンプト、続けて全ての画像を inline_data で並べる
        java.util.List<Map<String, Object>> parts = new java.util.ArrayList<>();
        parts.add(Map.of("text", PROMPT));
        for (ImageInput image : images) {
            parts.add(Map.of("inline_data", Map.of(
                    "mime_type", image.contentType(),
                    "data", Base64.getEncoder().encodeToString(image.bytes()))));
        }
        return Map.of(
                "contents", List.of(Map.of(
                        "parts", parts)),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "responseSchema", responseSchema()));
    }

    /** Geminiの構造化出力スキーマ。AnalysisResponse の形に合わせる。 */
    private Map<String, Object> responseSchema() {
        Map<String, Object> stringArray = Map.of(
                "type", "ARRAY",
                "items", Map.of("type", "STRING"));
        Map<String, Object> recipe = Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "title", Map.of("type", "STRING"),
                        "description", Map.of("type", "STRING"),
                        "usedIngredients", stringArray,
                        "missingIngredients", stringArray,
                        "steps", stringArray),
                "required", List.of("title", "description", "usedIngredients", "missingIngredients", "steps"));
        return Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "detectedIngredients", stringArray,
                        "recipes", Map.of("type", "ARRAY", "items", recipe)),
                "required", List.of("detectedIngredients", "recipes"));
    }

    /** Geminiレスポンス（candidates[0].content.parts[0].text のJSON文字列）を解析する。 */
    AnalysisResponse parseResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode text = root.path("candidates").path(0)
                    .path("content").path("parts").path(0).path("text");
            if (!text.isString() || text.asString().isBlank()) {
                throw new IllegalStateException("AIの応答が空でした");
            }
            AnalysisResponse parsed = objectMapper.readValue(text.asString(), AnalysisResponse.class);
            return normalize(parsed);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("Geminiの応答を読み取れませんでした: body={}", responseBody, e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AIの応答を読み取れませんでした。再試行してください", e);
        }
    }

    /** nullのリストを空リストに寄せ、候補が空ならエラーにする。 */
    private AnalysisResponse normalize(AnalysisResponse parsed) {
        if (parsed == null || parsed.recipes() == null || parsed.recipes().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AIからレシピ候補が返りませんでした。再試行してください");
        }
        List<RecipeCandidate> recipes = parsed.recipes().stream()
                .map(r -> new RecipeCandidate(
                        r.title(),
                        r.description() == null ? "" : r.description(),
                        r.usedIngredients() == null ? List.of() : r.usedIngredients(),
                        r.missingIngredients() == null ? List.of() : r.missingIngredients(),
                        r.steps() == null ? List.of() : r.steps()))
                .toList();
        return new AnalysisResponse(
                parsed.detectedIngredients() == null ? List.of() : parsed.detectedIngredients(),
                recipes);
    }
}
