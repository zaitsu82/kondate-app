package com.tomoyuki.kondate_app.service;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import com.tomoyuki.kondate_app.dto.IngredientExtractResponse;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Gemini API（generateContent）で、貼り付けた材料テキストから材料名だけを抽出する実接続実装。
 *
 * <p>{@code app.analysis.provider=gemini} のときだけ有効になる。
 * テキストのみの軽い呼び出しで、写真解析の1日上限には数えない
 * （乱用防止の別枠上限は {@code AnalysisProtectionFilter} が担う）。
 * APIキーは環境変数 {@code GEMINI_API_KEY} から読む想定で、コードには含めない。
 * テキストも結果も保存しない（ステートレス）。
 */
@Service
@ConditionalOnProperty(name = "app.analysis.provider", havingValue = "gemini")
public class GeminiIngredientExtractionService implements IngredientExtractionService {

    private static final Logger log = LoggerFactory.getLogger(GeminiIngredientExtractionService.class);

    static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    private static final String PROMPT = """
            あなたは日本の家庭料理に詳しいアシスタントです。
            以下はレシピサイトの材料欄をコピーしたテキストです。材料名と分量が交互に並んでいたり、
            同じ行に書かれていたりします。ここから材料名だけを抽出して、次のJSONだけを返してください。
            説明文やコードブロックは付けないでください。

            - ingredients: 材料名だけを出現順に挙げる。分量・単位（大１、200〜250CC、１個、適量など）、
              「材料」等の見出し、「2人分」等の人数は除く
            - 材料名の後ろの括弧書きの補足（例：小麦粉(薄力粉or強力粉)）は落として「小麦粉」だけにする
            - 同じ材料が複数回出てきても1回だけ挙げる。テキストにない材料を推測で増やさない
            - 材料が読み取れない場合は ingredients を空にする

            --- テキストここから ---
            %s
            --- テキストここまで ---
            """;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final int maxRetries;
    private final Duration initialBackoff;

    @Autowired
    public GeminiIngredientExtractionService(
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
    GeminiIngredientExtractionService(RestClient restClient, ObjectMapper objectMapper,
            String apiKey, String model) {
        this(restClient, objectMapper, apiKey, model, 3, Duration.ofSeconds(1));
    }

    /** テスト用：リトライ回数と待機時間も差し替え、待たずに検証できるようにする。 */
    GeminiIngredientExtractionService(RestClient restClient, ObjectMapper objectMapper, String apiKey,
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
    public List<String> extract(String text) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "GEMINI_API_KEY が設定されていません。環境変数を設定して再起動してください");
        }
        String responseBody = GeminiRetry.execute(() -> {
            return restClient.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(buildRequest(text))
                    .retrieve()
                    .body(String.class);
        }, maxRetries, initialBackoff,
                "材料の抽出に失敗しました。時間をおいて再試行してください", log);
        return parseResponse(responseBody);
    }

    private Map<String, Object> buildRequest(String text) {
        return Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", PROMPT.formatted(text))))),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "responseSchema", responseSchema()));
    }

    /** Geminiの構造化出力スキーマ。IngredientExtractResponse の形に合わせる。 */
    private Map<String, Object> responseSchema() {
        return Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "ingredients", Map.of(
                                "type", "ARRAY",
                                "items", Map.of("type", "STRING"))),
                "required", List.of("ingredients"));
    }

    /** Geminiレスポンス（candidates[0].content.parts[0].text のJSON文字列）を解析する。 */
    List<String> parseResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode text = root.path("candidates").path(0)
                    .path("content").path("parts").path(0).path("text");
            if (!text.isString() || text.asString().isBlank()) {
                throw new IllegalStateException("AIの応答が空でした");
            }
            IngredientExtractResponse parsed =
                    objectMapper.readValue(text.asString(), IngredientExtractResponse.class);
            if (parsed == null || parsed.ingredients() == null) {
                return List.of();
            }
            // 空文字と重複を落とし、出現順を保つ
            LinkedHashSet<String> ingredients = new LinkedHashSet<>();
            for (String ingredient : parsed.ingredients()) {
                if (ingredient != null && !ingredient.isBlank()) {
                    ingredients.add(ingredient.trim());
                }
            }
            return List.copyOf(ingredients);
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("Geminiの応答を読み取れませんでした: body={}", responseBody, e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AIの応答を読み取れませんでした。再試行してください", e);
        }
    }
}
