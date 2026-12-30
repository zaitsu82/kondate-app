package com.tomoyuki.kondate_app.service;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;
import com.tomoyuki.kondate_app.dto.ImageInput;
import com.tomoyuki.kondate_app.dto.RecipeCandidate;

/**
 * W3骨格用のモック実装。画像の中身は見ず、固定の解析結果を返す。
 *
 * <p>W4でAI実接続の実装を追加したら、{@code app.analysis.provider=gemini}
 * のように切り替えてこちらは無効化する（プロパティ未設定時はモックが有効）。
 */
@Service
@ConditionalOnProperty(name = "app.analysis.provider", havingValue = "mock", matchIfMissing = true)
public class MockRecipeAnalysisService implements RecipeAnalysisService {

    @Override
    public AnalysisResponse analyze(List<ImageInput> images) {
        return new AnalysisResponse(
                List.of("卵", "キャベツ", "豚こま肉", "玉ねぎ", "にんじん"),
                List.of(
                        new RecipeCandidate(
                                "豚肉とキャベツの卵炒め",
                                "冷蔵庫の定番食材だけで作れる、ご飯が進む炒め物",
                                List.of("卵", "キャベツ", "豚こま肉"),
                                List.of(),
                                List.of(
                                        "卵を半熟に炒めて取り出す",
                                        "豚こま肉とキャベツを炒める",
                                        "卵を戻して塩こしょうで味を整える")),
                        new RecipeCandidate(
                                "野菜たっぷり味噌汁と卵焼き",
                                "余り野菜をまとめて使える和食の組み合わせ",
                                List.of("卵", "玉ねぎ", "にんじん", "キャベツ"),
                                List.of("味噌", "だし"),
                                List.of(
                                        "野菜を食べやすい大きさに切る",
                                        "だしで煮て味噌を溶き入れる",
                                        "卵焼きを焼いて添える")),
                        new RecipeCandidate(
                                "豚肉と玉ねぎの生姜焼き",
                                "玉ねぎの甘みでご飯が進む定番おかず",
                                List.of("豚こま肉", "玉ねぎ"),
                                List.of("生姜", "みりん"),
                                List.of(
                                        "豚こま肉に下味をつける",
                                        "玉ねぎと一緒に炒める",
                                        "生姜だれを絡めて仕上げる"))));
    }
}
