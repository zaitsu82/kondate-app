package com.tomoyuki.kondate_app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.ObjectMapper;

/**
 * Gemini材料抽出のテスト。MockRestServiceServerでHTTPを差し替え、実APIは呼ばない。
 */
class GeminiIngredientExtractionServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private GeminiIngredientExtractionService serviceWith(MockRestServiceServer[] serverHolder,
            String apiKey) {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(GeminiIngredientExtractionService.BASE_URL);
        serverHolder[0] = MockRestServiceServer.bindTo(builder).build();
        return new GeminiIngredientExtractionService(
                builder.build(), objectMapper, apiKey, "gemini-3.5-flash-lite");
    }

    /** リトライ待機を0にして、待たずに再試行を検証できるサービス。 */
    private GeminiIngredientExtractionService retryServiceWith(MockRestServiceServer[] serverHolder) {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(GeminiIngredientExtractionService.BASE_URL);
        serverHolder[0] = MockRestServiceServer.bindTo(builder).build();
        return new GeminiIngredientExtractionService(builder.build(), objectMapper, "test-key",
                "gemini-3.5-flash-lite", 3, Duration.ZERO);
    }

    private String successResponse() {
        String innerJson = "{\"ingredients\":[\"牛乳\"]}";
        return objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson)))))));
    }

    @Test
    void Geminiの応答から材料名だけを取り出せる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiIngredientExtractionService service = serviceWith(holder, "test-key");
        String innerJson = "{\"ingredients\":[\"バター\",\"小麦粉\",\"牛乳\",\"固形コンソメ\",\"塩こしょう\",\"牛乳\",\"\"]}";
        String geminiResponse = objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson)))))));

        holder[0].expect(requestTo(GeminiIngredientExtractionService.BASE_URL
                        + "/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                // 貼り付けテキストがプロンプトに含まれて送られる
                .andExpect(jsonPath("$.contents[0].parts[0].text")
                        .value(org.hamcrest.Matchers.containsString("200〜250CC")))
                .andRespond(withSuccess(geminiResponse, MediaType.APPLICATION_JSON));

        List<String> result = service.extract(
                "材料\n2人分\nバター\n大１\n小麦粉(薄力粉or強力粉)\n大２\n牛乳\n200〜250CC\n固形コンソメ\n１個\n塩こしょう\n適量");

        // 重複と空文字は落ちる
        assertThat(result).containsExactly("バター", "小麦粉", "牛乳", "固形コンソメ", "塩こしょう");
        holder[0].verify();
    }

    @Test
    void APIキーが未設定なら分かりやすいエラーになる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiIngredientExtractionService service = serviceWith(holder, "");

        assertThatThrownBy(() -> service.extract("牛乳\n200CC"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> {
                    ResponseStatusException ex = (ResponseStatusException) e;
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
                    assertThat(ex.getReason()).contains("GEMINI_API_KEY");
                });
    }

    @Test
    void Geminiがエラーを返したら502になる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiIngredientExtractionService service = serviceWith(holder, "test-key");
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withServerError());

        assertThatThrownBy(() -> service.extract("牛乳\n200CC"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void 混雑503なら再試行して成功する() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiIngredientExtractionService service = retryServiceWith(holder);
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withSuccess(successResponse(), MediaType.APPLICATION_JSON));

        assertThat(service.extract("牛乳\n200CC")).containsExactly("牛乳");
        holder[0].verify();
    }

    @Test
    void 再試行上限まで429なら502になる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiIngredientExtractionService service = retryServiceWith(holder);
        // 初回＋再試行3回＝4回とも429
        for (int i = 0; i < 4; i++) {
            holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                    .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        }

        assertThatThrownBy(() -> service.extract("牛乳\n200CC"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
        holder[0].verify();
    }
}
