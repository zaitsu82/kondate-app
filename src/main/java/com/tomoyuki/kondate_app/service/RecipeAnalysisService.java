package com.tomoyuki.kondate_app.service;

import java.util.List;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;
import com.tomoyuki.kondate_app.dto.ImageInput;

/**
 * 冷蔵庫写真からレシピ候補を提案する解析サービス。
 *
 * <p>W3ではモック実装（{@link MockRecipeAnalysisService}）を使い、
 * W4でGemini等のビジョンモデル実装に差し替える。差し替えは
 * {@code app.analysis.provider} プロパティで切り替える想定で、
 * コントローラー側はこのインターフェースだけに依存する。
 */
public interface RecipeAnalysisService {

    /**
     * 冷蔵庫・野菜室など、複数枚の写真をまとめて解析する。
     *
     * @param images アップロードされた画像（1枚以上。保存しない）
     * @return 全ての写真から読み取れた材料とレシピ候補
     */
    AnalysisResponse analyze(List<ImageInput> images);

    /**
     * 1枚だけの解析（従来互換）。複数枚版へ委譲する。
     *
     * @param imageBytes  アップロードされた画像のバイト列（保存しない）
     * @param contentType 画像のContent-Type（例: image/jpeg）
     * @return 読み取れた材料とレシピ候補
     */
    default AnalysisResponse analyze(byte[] imageBytes, String contentType) {
        return analyze(List.of(new ImageInput(imageBytes, contentType)));
    }
}
