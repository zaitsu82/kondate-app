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
    void 複数枚の画像をまとめて送れる() throws Exception {
        MockMultipartFile fridge = new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});
        MockMultipartFile vegetableRoom = new MockMultipartFile(
                "image", "vegetable.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {4, 5, 6});
        MockMultipartFile freezer = new MockMultipartFile(
                "image", "freezer.png", MediaType.IMAGE_PNG_VALUE, new byte[] {7, 8, 9});

        mockMvc.perform(multipart("/api/analyses").file(fridge).file(vegetableRoom).file(freezer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedIngredients").isArray())
                .andExpect(jsonPath("$.recipes.length()").value(3));
    }

    @Test
    void 複数枚の中に画像以外が混ざると400になる() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});
        MockMultipartFile text = new MockMultipartFile(
                "image", "memo.txt", MediaType.TEXT_PLAIN_VALUE, "hello".getBytes());

        mockMvc.perform(multipart("/api/analyses").file(image).file(text))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 上限を超える枚数は400になる() throws Exception {
        var request = multipart("/api/analyses");
        for (int i = 0; i < AnalysisController.MAX_IMAGES + 1; i++) {
            request.file(new MockMultipartFile(
                    "image", "fridge" + i + ".jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1}));
        }

        mockMvc.perform(request)
                .andExpect(status().isBadRequest());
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

    @Test
    void 一週間献立は七日分と週分買い物リストが返る() throws Exception {
        MockMultipartFile fridge = new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});
        MockMultipartFile vegetableRoom = new MockMultipartFile(
                "image", "vegetable.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {4, 5, 6});

        mockMvc.perform(multipart("/api/analyses/weekly").file(fridge).file(vegetableRoom))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedIngredients[0]").value("卵"))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[0].day").value(1))
                .andExpect(jsonPath("$.days[6].day").value(7))
                .andExpect(jsonPath("$.days[0].title").value("豚肉とキャベツの卵炒め"))
                .andExpect(jsonPath("$.days[0].usedIngredients").isArray())
                .andExpect(jsonPath("$.shoppingList").isArray())
                // 各日の不足材料が重複なしで週分にまとまっている
                .andExpect(jsonPath("$.shoppingList[0]").value("生姜"))
                .andExpect(jsonPath("$.shoppingList[?(@ == '味噌')]").isNotEmpty());
    }

    @Test
    void 一週間献立でも空ファイルは400になる() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "image", "empty.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[0]);

        mockMvc.perform(multipart("/api/analyses/weekly").file(image))
                .andExpect(status().isBadRequest());
    }
}
