package com.tomoyuki.kondate_app.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * provider=gemini でGemini実装がDIされること（ObjectMapper等の配線含む）を確認する。
 * APIキーは空でも起動でき、エラーは解析時に返る想定。
 */
@SpringBootTest(properties = {
        "app.analysis.provider=gemini",
        "app.gemini.api-key="
})
class GeminiWiringTest {

    @Autowired
    private RecipeAnalysisService recipeAnalysisService;

    @Test
    void gemini指定でGemini実装が使われる() {
        assertThat(recipeAnalysisService).isInstanceOf(GeminiRecipeAnalysisService.class);
    }
}
