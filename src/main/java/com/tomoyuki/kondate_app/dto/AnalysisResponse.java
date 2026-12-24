package com.tomoyuki.kondate_app.dto;

import java.util.List;

/**
 * 冷蔵庫写真の解析結果。写真も結果も保存せず、その場で返すだけ（ステートレス）。
 *
 * @param detectedIngredients 写真から読み取れた材料
 * @param recipes             レシピ候補（2〜3件）
 */
public record AnalysisResponse(
        List<String> detectedIngredients,
        List<RecipeCandidate> recipes) {
}
