package com.tomoyuki.kondate_app.dto;

/**
 * 材料抽出APIのリクエスト。クックパッド等の材料欄をコピーしたテキストをそのまま渡す。
 *
 * @param text 材料名と分量が混ざった貼り付けテキスト（保存しない）
 */
public record IngredientExtractRequest(String text) {
}
