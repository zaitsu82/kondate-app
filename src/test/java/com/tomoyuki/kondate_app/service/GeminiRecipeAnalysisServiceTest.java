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

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;
import com.tomoyuki.kondate_app.dto.ImageInput;
import com.tomoyuki.kondate_app.dto.WeeklyMenuResponse;

import tools.jackson.databind.ObjectMapper;

/**
 * Gemini実接続のテスト。MockRestServiceServerでHTTPを差し替え、実APIは呼ばない。
 */
class GeminiRecipeAnalysisServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private GeminiRecipeAnalysisService serviceWith(MockRestServiceServer[] serverHolder, String apiKey) {
        RestClient.Builder builder = RestClient.builder().baseUrl(GeminiRecipeAnalysisService.BASE_URL);
        serverHolder[0] = MockRestServiceServer.bindTo(builder).build();
        return new GeminiRecipeAnalysisService(builder.build(), objectMapper, apiKey, "gemini-3.5-flash-lite");
    }

    /** リトライ待機を0にして、待たずに再試行を検証できるサービス。 */
    private GeminiRecipeAnalysisService retryServiceWith(MockRestServiceServer[] serverHolder) {
        RestClient.Builder builder = RestClient.builder().baseUrl(GeminiRecipeAnalysisService.BASE_URL);
        serverHolder[0] = MockRestServiceServer.bindTo(builder).build();
        return new GeminiRecipeAnalysisService(builder.build(), objectMapper, "test-key",
                "gemini-3.5-flash-lite", 3, Duration.ZERO);
    }

    private String successResponse() {
        String innerJson = """
                {"detectedIngredients":["卵"],
                 "recipes":[{"title":"卵焼き","description":"定番",
                   "usedIngredients":["卵"],"missingIngredients":[],
                   "steps":["焼く"]}]}
                """;
        return objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson)))))));
    }

    private String weeklySuccessResponse() {
        StringBuilder days = new StringBuilder();
        for (int day = 1; day <= 7; day++) {
            if (day > 1) days.append(",");
            // 味噌は2日分に登場させ、買い物リストで重複が落ちることを確認する
            String missing = day <= 2 ? "[\"味噌\"]" : "[\"材料" + day + "\"]";
            days.append("{\"day\":").append(day)
                    .append(",\"title\":\"献立").append(day).append("\"")
                    .append(",\"description\":\"説明\",\"usedIngredients\":[\"卵\"]")
                    .append(",\"missingIngredients\":").append(missing)
                    .append(",\"steps\":[\"作る\"]}");
        }
        String innerJson = "{\"detectedIngredients\":[\"卵\",\"キャベツ\"],\"days\":["
                + days + "]}";
        return objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson)))))));
    }

    @Test
    void Geminiの応答JSONを解析結果に変換できる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = serviceWith(holder, "test-key");
        String innerJson = """
                {"detectedIngredients":["卵","キャベツ"],
                 "recipes":[{"title":"卵とキャベツの炒め物","description":"簡単な炒め物",
                   "usedIngredients":["卵","キャベツ"],"missingIngredients":[],
                   "steps":["切る","炒める"]},
                  {"title":"キャベツの味噌汁","description":"定番の汁物",
                   "usedIngredients":["キャベツ"],"missingIngredients":["味噌"],
                   "steps":["煮る","味噌を溶く"]}]}
                """;
        String geminiResponse = objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson)))))));

        holder[0].expect(requestTo(GeminiRecipeAnalysisService.BASE_URL
                        + "/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.contents[0].parts[1].inline_data.mime_type").value("image/jpeg"))
                .andRespond(withSuccess(geminiResponse, MediaType.APPLICATION_JSON));

        AnalysisResponse result = service.analyze(new byte[] {1, 2, 3}, "image/jpeg");

        assertThat(result.detectedIngredients()).containsExactly("卵", "キャベツ");
        assertThat(result.recipes()).hasSize(2);
        assertThat(result.recipes().get(0).title()).isEqualTo("卵とキャベツの炒め物");
        assertThat(result.recipes().get(1).missingIngredients()).containsExactly("味噌");
        holder[0].verify();
    }

    @Test
    void 複数枚の画像が全てGeminiへ渡る() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = serviceWith(holder, "test-key");
        String innerJson = """
                {"detectedIngredients":["卵","にんじん"],
                 "recipes":[{"title":"にんじんと卵の炒め物","description":"簡単な炒め物",
                   "usedIngredients":["卵","にんじん"],"missingIngredients":[],
                   "steps":["切る","炒める"]},
                  {"title":"にんじんの味噌汁","description":"定番の汁物",
                   "usedIngredients":["にんじん"],"missingIngredients":["味噌"],
                   "steps":["煮る","味噌を溶く"]}]}
                """;
        String geminiResponse = objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson)))))));

        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andExpect(method(HttpMethod.POST))
                // parts[0]=プロンプト、parts[1..]=画像が送った順に全枚並ぶ
                .andExpect(jsonPath("$.contents[0].parts.length()").value(3))
                .andExpect(jsonPath("$.contents[0].parts[1].inline_data.mime_type").value("image/jpeg"))
                .andExpect(jsonPath("$.contents[0].parts[2].inline_data.mime_type").value("image/png"))
                .andRespond(withSuccess(geminiResponse, MediaType.APPLICATION_JSON));

        AnalysisResponse result = service.analyze(java.util.List.of(
                new ImageInput(new byte[] {1, 2, 3}, "image/jpeg"),
                new ImageInput(new byte[] {4, 5, 6}, "image/png")));

        assertThat(result.detectedIngredients()).containsExactly("卵", "にんじん");
        holder[0].verify();
    }

    @Test
    void APIキーが未設定なら分かりやすいエラーになる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = serviceWith(holder, "");

        assertThatThrownBy(() -> service.analyze(new byte[] {1}, "image/jpeg"))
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
        GeminiRecipeAnalysisService service = serviceWith(holder, "test-key");
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withServerError());

        assertThatThrownBy(() -> service.analyze(new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void 応答がJSONとして読めなければ502になる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = serviceWith(holder, "test-key");
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.analyze(new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void 混雑503なら再試行して成功する() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = retryServiceWith(holder);
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withSuccess(successResponse(), MediaType.APPLICATION_JSON));

        AnalysisResponse result = service.analyze(new byte[] {1}, "image/jpeg");

        assertThat(result.recipes().get(0).title()).isEqualTo("卵焼き");
        holder[0].verify();
    }

    @Test
    void レート制限429なら再試行して成功する() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = retryServiceWith(holder);
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withSuccess(successResponse(), MediaType.APPLICATION_JSON));

        AnalysisResponse result = service.analyze(new byte[] {1}, "image/jpeg");

        assertThat(result.detectedIngredients()).containsExactly("卵");
        holder[0].verify();
    }

    @Test
    void 再試行上限まで503なら502になる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = retryServiceWith(holder);
        // 初回＋再試行3回＝4回とも503
        for (int i = 0; i < 4; i++) {
            holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                    .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        }

        assertThatThrownBy(() -> service.analyze(new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
        holder[0].verify();
    }

    @Test
    void 対象外のエラーは再試行せず502になる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = retryServiceWith(holder);
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> service.analyze(new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
        // 期待した1回だけ呼ばれたことを確認（再試行していたらverifyで落ちる）
        holder[0].verify();
    }

    @Test
    void 一週間献立の応答を七日分と買い物リストに変換できる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = serviceWith(holder, "test-key");
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andExpect(method(HttpMethod.POST))
                // プロンプトに食材ロス方針（傷みやすい順・使い回し）が入っている
                .andExpect(jsonPath("$.contents[0].parts[0].text",
                        org.hamcrest.Matchers.containsString("傷みやすい食材")))
                .andExpect(jsonPath("$.contents[0].parts[0].text",
                        org.hamcrest.Matchers.containsString("7日分")))
                .andExpect(jsonPath("$.contents[0].parts.length()").value(2))
                .andRespond(withSuccess(weeklySuccessResponse(), MediaType.APPLICATION_JSON));

        WeeklyMenuResponse result = service.analyzeWeekly(java.util.List.of(
                new ImageInput(new byte[] {1, 2, 3}, "image/jpeg")));

        assertThat(result.detectedIngredients()).containsExactly("卵", "キャベツ");
        assertThat(result.days()).hasSize(7);
        assertThat(result.days().get(0).day()).isEqualTo(1);
        assertThat(result.days().get(6).day()).isEqualTo(7);
        // 味噌は2日分に出ても買い物リストでは1回だけ
        assertThat(result.shoppingList()).containsExactly(
                "味噌", "材料3", "材料4", "材料5", "材料6", "材料7");
        holder[0].verify();
    }

    @Test
    void 一週間献立が七日分そろわなければ502になる() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = serviceWith(holder, "test-key");
        String innerJson = "{\"detectedIngredients\":[\"卵\"],\"days\":["
                + "{\"day\":1,\"title\":\"卵焼き\",\"description\":\"定番\","
                + "\"usedIngredients\":[\"卵\"],\"missingIngredients\":[],\"steps\":[\"焼く\"]}]}";
        String geminiResponse = objectMapper.writeValueAsString(java.util.Map.of(
                "candidates", java.util.List.of(java.util.Map.of(
                        "content", java.util.Map.of(
                                "parts", java.util.List.of(java.util.Map.of("text", innerJson)))))));
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withSuccess(geminiResponse, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.analyzeWeekly(java.util.List.of(
                new ImageInput(new byte[] {1}, "image/jpeg"))))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_GATEWAY));
        holder[0].verify();
    }

    @Test
    void 一週間献立も混雑503なら再試行して成功する() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        GeminiRecipeAnalysisService service = retryServiceWith(holder);
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        holder[0].expect(requestTo(org.hamcrest.Matchers.containsString(":generateContent")))
                .andRespond(withSuccess(weeklySuccessResponse(), MediaType.APPLICATION_JSON));

        WeeklyMenuResponse result = service.analyzeWeekly(java.util.List.of(
                new ImageInput(new byte[] {1}, "image/jpeg")));

        assertThat(result.days()).hasSize(7);
        holder[0].verify();
    }
}
