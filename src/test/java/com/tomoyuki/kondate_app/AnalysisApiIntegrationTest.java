package com.tomoyuki.kondate_app;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 実サーバー起動時と同じ全構成での統合テスト。
 * スライステストでは拾えないセキュリティフィルタ全体の挙動を確認する。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AnalysisApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 認証なしで解析APIに画像を送れる() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});

        mockMvc.perform(multipart("/api/analyses").file(image))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedIngredients").isArray());
    }

    @Test
    void 認証なしで解析APIに複数枚の画像を送れる() throws Exception {
        MockMultipartFile fridge = new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});
        MockMultipartFile vegetableRoom = new MockMultipartFile(
                "image", "vegetable.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {4, 5, 6});

        mockMvc.perform(multipart("/api/analyses").file(fridge).file(vegetableRoom))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedIngredients").isArray());
    }

    @Test
    void 認証なしで材料抽出APIにテキストを送れる() throws Exception {
        mockMvc.perform(post("/api/ingredients/extract")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"材料\\n2人分\\nバター\\n大１\\n牛乳\\n200〜250CC\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients[0]").value("バター"))
                .andExpect(jsonPath("$.ingredients[1]").value("牛乳"));
    }

    @Test
    void エラーページは認証なしで通る() throws Exception {
        // 実サーバーでは例外時に /error へディスパッチされる。
        // ここが認証必須だと本来のエラー（400/502等）が403に化ける。
        mockMvc.perform(get("/error"))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void 認証なしで一週間献立APIに画像を送れる() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "image", "fridge.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[] {1, 2, 3});

        mockMvc.perform(multipart("/api/analyses/weekly").file(image))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.shoppingList").isArray());
    }
}
