package com.tomoyuki.kondate_app.service;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;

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
     * @param imageBytes  アップロードされた画像のバイト列（保存しない）
     * @param contentType 画像のContent-Type（例: image/jpeg）
     * @return 読み取れた材料とレシピ候補
     */
    AnalysisResponse analyze(byte[] imageBytes, String contentType);
}
