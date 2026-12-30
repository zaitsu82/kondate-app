package com.tomoyuki.kondate_app.service;

import java.util.List;

/**
 * レシピサイトの材料欄をコピーしたテキストから、材料名だけを抽出するサービス。
 *
 * <p>クックパッド等からコピーすると「材料名」と「分量」が交互に並ぶなど
 * 表記ゆれが大きいため、写真解析と同じく {@code app.analysis.provider} で
 * モック／Gemini実接続を切り替える。
 */
public interface IngredientExtractionService {

    /**
     * @param text 材料名と分量が混ざったテキスト（保存しない）
     * @return 材料名だけのリスト（出現順、重複なし。抽出できなければ空）
     */
    List<String> extract(String text);
}
