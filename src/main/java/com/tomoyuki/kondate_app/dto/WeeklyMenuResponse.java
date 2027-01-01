package com.tomoyuki.kondate_app.dto;

import java.util.List;

/**
 * 1週間分の夜ご飯献立。写真も結果も保存せず、その場で返すだけ（ステートレス）。
 *
 * @param detectedIngredients 写真から読み取れた材料
 * @param days                7日分の献立（1日目から傷みやすい食材を使う順番）
 * @param shoppingList        7日分の不足材料を重複なしでまとめた買い物リスト
 */
public record WeeklyMenuResponse(
        List<String> detectedIngredients,
        List<DayMenu> days,
        List<String> shoppingList) {

    /**
     * 7日分の不足材料を、出現順のまま重複なしでまとめる。
     * AIに買い物リストを別途作らせると各日の不足材料とズレるため、
     * サーバー側で各日から機械的に集計して一致を保証する。
     */
    public static List<String> aggregateShoppingList(List<DayMenu> days) {
        java.util.LinkedHashSet<String> items = new java.util.LinkedHashSet<>();
        for (DayMenu day : days) {
            if (day.missingIngredients() == null) {
                continue;
            }
            for (String item : day.missingIngredients()) {
                if (item != null && !item.isBlank()) {
                    items.add(item.trim());
                }
            }
        }
        return List.copyOf(items);
    }
}
