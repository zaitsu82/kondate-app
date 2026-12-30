package com.tomoyuki.kondate_app.dto;

import java.util.List;

/**
 * 材料抽出APIのレスポンス。分量を落とした材料名だけを返す。
 *
 * @param ingredients 抽出された材料名（出現順、重複なし）
 */
public record IngredientExtractResponse(List<String> ingredients) {
}
