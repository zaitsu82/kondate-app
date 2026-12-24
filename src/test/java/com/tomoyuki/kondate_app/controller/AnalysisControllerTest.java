package com.tomoyuki.kondate_app.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import com.tomoyuki.kondate_app.config.SecurityConfig;
import com.tomoyuki.kondate_app.service.MockRecipeAnalysisService;

/**
 * 解析APIのスライステスト。サービスはモック実装をそのまま使い、
 * 認証なしで通ること（SecurityConfig）も含めて確認する。
 */
@WebMvcTest(AnalysisController.class)
@Import({SecurityConfig.class, MockRecipeAnalysisService.class})
class AnalysisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 画像を送ると材料とレシピ候補が返る() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});

        mockMvc.perform(multipart("/api/analyses").file(image))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedIngredients").isArray())
                .andExpect(jsonPath("$.detectedIngredients[0]").value("卵"))
                .andExpect(jsonPath("$.recipes.length()").value(3))
                .andExpect(jsonPath("$.recipes[0].title").value("豚肉とキャベツの卵炒め"))
                .andExpect(jsonPath("$.recipes[0].missingIngredients").isArray())
                .andExpect(jsonPath("$.recipes[1].missingIngredients[0]").value("味噌"));
    }

    @Test
    void 空ファイルは400になる() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "image", "empty.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[0]);

        mockMvc.perform(multipart("/api/analyses").file(image))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 画像以外は400になる() throws Exception {
        MockMultipartFile text = new MockMultipartFile(
                "image", "memo.txt", MediaType.TEXT_PLAIN_VALUE, "hello".getBytes());

        mockMvc.perform(multipart("/api/analyses").file(text))
                .andExpect(status().isBadRequest());
    }
}
