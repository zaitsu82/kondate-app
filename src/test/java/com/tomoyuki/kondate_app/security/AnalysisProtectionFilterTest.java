package com.tomoyuki.kondate_app.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.tomoyuki.kondate_app.config.SecurityConfig;
import com.tomoyuki.kondate_app.controller.AnalysisController;
import com.tomoyuki.kondate_app.controller.IngredientExtractController;
import com.tomoyuki.kondate_app.service.MockIngredientExtractionService;
import com.tomoyuki.kondate_app.service.MockRecipeAnalysisService;

/**
 * APP_KEY設定時の簡易キー必須と、IP単位の日次回数制限（上限2回）の確認。
 * テスト同士でカウンタを共有しないよう、IPはテストごとに変える。
 */
@WebMvcTest({AnalysisController.class, IngredientExtractController.class})
@Import({SecurityConfig.class, MockRecipeAnalysisService.class,
        MockIngredientExtractionService.class, AnalysisProtectionFilter.class})
@TestPropertySource(properties = {
        "app.security.app-key=test-key",
        "app.analysis.daily-limit=2",
        "app.ingredients.daily-limit=1"
})
class AnalysisProtectionFilterTest {

    @Autowired
    private MockMvc mockMvc;

    private MockMultipartFile image() {
        return new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});
    }

    private RequestPostProcessor fromIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    @Test
    void キーなしは401になる() throws Exception {
        mockMvc.perform(multipart("/api/analyses").file(image()).with(fromIp("192.0.2.10")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void キー不一致は401になる() throws Exception {
        mockMvc.perform(multipart("/api/analyses").file(image())
                        .header("X-App-Key", "wrong-key").with(fromIp("192.0.2.11")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void キーが合えば通る() throws Exception {
        mockMvc.perform(multipart("/api/analyses").file(image())
                        .header("X-App-Key", "test-key").with(fromIp("192.0.2.12")))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder extract() {
        return post("/api/ingredients/extract")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"牛乳\\n200CC\"}");
    }

    @Test
    void 材料抽出もキーなしは401になる() throws Exception {
        mockMvc.perform(extract().with(fromIp("192.0.2.20")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 材料抽出は別枠上限で写真解析の上限を消費しない() throws Exception {
        // 材料抽出の上限は1回。2回目は429
        mockMvc.perform(extract().header("X-App-Key", "test-key").with(fromIp("192.0.2.21")))
                .andExpect(status().isOk());
        mockMvc.perform(extract().header("X-App-Key", "test-key").with(fromIp("192.0.2.21")))
                .andExpect(status().isTooManyRequests());
        // 同じIPでも写真解析は別枠なので通る
        mockMvc.perform(multipart("/api/analyses").file(image())
                        .header("X-App-Key", "test-key").with(fromIp("192.0.2.21")))
                .andExpect(status().isOk());
    }

    @Test
    void 上限を超えると429になる() throws Exception {
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(multipart("/api/analyses").file(image())
                            .header("X-App-Key", "test-key").with(fromIp("192.0.2.13")))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(multipart("/api/analyses").file(image())
                        .header("X-App-Key", "test-key").with(fromIp("192.0.2.13")))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void 一週間献立もキーなしは401になる() throws Exception {
        mockMvc.perform(multipart("/api/analyses/weekly").file(image()).with(fromIp("192.0.2.30")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 一週間献立は写真解析と同じ枠で数える() throws Exception {
        // 写真解析の上限は2回。1週間献立1回＋通常解析1回で上限に達し、次は429
        mockMvc.perform(multipart("/api/analyses/weekly").file(image())
                        .header("X-App-Key", "test-key").with(fromIp("192.0.2.31")))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/analyses").file(image())
                        .header("X-App-Key", "test-key").with(fromIp("192.0.2.31")))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/analyses/weekly").file(image())
                        .header("X-App-Key", "test-key").with(fromIp("192.0.2.31")))
                .andExpect(status().isTooManyRequests());
    }
}
