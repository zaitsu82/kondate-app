package com.tomoyuki.kondate_app.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.tomoyuki.kondate_app.config.SecurityConfig;
import com.tomoyuki.kondate_app.service.MockIngredientExtractionService;

/**
 * 材料抽出APIのスライステスト。サービスはモック実装をそのまま使い、
 * 認証なしで通ること（SecurityConfig）も含めて確認する。
 */
@WebMvcTest(IngredientExtractController.class)
@Import({SecurityConfig.class, MockIngredientExtractionService.class})
class IngredientExtractControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void クックパッド形式の貼り付けから材料名だけが返る() throws Exception {
        String body = """
                {"text":"材料\\n2人分\\nバター\\n大１\\n小麦粉(薄力粉or強力粉)\\n大２\\n牛乳\\n200〜250CC\\n固形コンソメ\\n１個\\n塩こしょう\\n適量"}
                """;

        mockMvc.perform(post("/api/ingredients/extract")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients.length()").value(5))
                .andExpect(jsonPath("$.ingredients[0]").value("バター"))
                .andExpect(jsonPath("$.ingredients[1]").value("小麦粉(薄力粉or強力粉)"))
                .andExpect(jsonPath("$.ingredients[2]").value("牛乳"))
                .andExpect(jsonPath("$.ingredients[3]").value("固形コンソメ"))
                .andExpect(jsonPath("$.ingredients[4]").value("塩こしょう"));
    }

    @Test
    void 空テキストは400になる() throws Exception {
        mockMvc.perform(post("/api/ingredients/extract")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 長すぎるテキストは400になる() throws Exception {
        String body = "{\"text\":\"" + "あ".repeat(IngredientExtractController.MAX_TEXT_LENGTH + 1) + "\"}";

        mockMvc.perform(post("/api/ingredients/extract")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }
}
