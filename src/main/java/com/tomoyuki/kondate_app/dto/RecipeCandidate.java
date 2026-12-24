package com.tomoyuki.kondate_app.dto;

import java.util.List;

/**
 * レシピ候補1件。
 *
 * @param title              料理名
 * @param description        どんな料理かの短い説明
 * @param usedIngredients    冷蔵庫にある材料のうち使うもの
 * @param missingIngredients 家にない材料（買い物リストの元になる）
 * @param steps              簡単な手順
 */
public record RecipeCandidate(
        String title,
        String description,
        List<String> usedIngredients,
        List<String> missingIngredients,
        List<String> steps) {
}
