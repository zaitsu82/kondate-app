package com.tomoyuki.kondate_app.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import com.tomoyuki.kondate_app.service.MockRecipeAnalysisService;

/**
 * APP_KEY設定時の簡易キー必須と、IP単位の日次回数制限（上限2回）の確認。
 * テスト同士でカウンタを共有しないよう、IPはテストごとに変える。
 */
@WebMvcTest(AnalysisController.class)
@Import({SecurityConfig.class, MockRecipeAnalysisService.class, AnalysisProtectionFilter.class})
@TestPropertySource(properties = {
        "app.security.app-key=test-key",
        "app.analysis.daily-limit=2"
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
}
