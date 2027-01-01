package com.tomoyuki.kondate_app.dto;

import java.util.List;

/**
 * 1週間献立のうち1日分（夜ご飯）。
 *
 * @param day                何日目か（1〜7。1日目から傷みやすい食材を使う順番）
 * @param title              料理名
 * @param description        どんな料理かの短い説明
 * @param usedIngredients    冷蔵庫にある材料のうち使うもの
 * @param missingIngredients 家にない材料（週分の買い物リストの元になる）
 * @param steps              簡単な手順
 */
public record DayMenu(
        int day,
        String title,
        String description,
        List<String> usedIngredients,
        List<String> missingIngredients,
        List<String> steps) {
}
