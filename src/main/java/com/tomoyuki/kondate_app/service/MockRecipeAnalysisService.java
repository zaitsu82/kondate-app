package com.tomoyuki.kondate_app.service;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;
import com.tomoyuki.kondate_app.dto.ImageInput;
import com.tomoyuki.kondate_app.dto.DayMenu;
import com.tomoyuki.kondate_app.dto.RecipeCandidate;
import com.tomoyuki.kondate_app.dto.WeeklyMenuResponse;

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

    @Override
    public WeeklyMenuResponse analyzeWeekly(List<ImageInput> images) {
        // 傷みやすい順（葉物・肉・卵を先に、根菜は後半）に使い切る想定の固定献立
        List<DayMenu> days = List.of(
                new DayMenu(1, "豚肉とキャベツの卵炒め",
                        "傷みやすいキャベツと豚こま肉を初日に使い切る炒め物",
                        List.of("卵", "キャベツ", "豚こま肉"), List.of(),
                        List.of("卵を半熟に炒めて取り出す", "豚こま肉とキャベツを炒める", "卵を戻して塩こしょうで味を整える")),
                new DayMenu(2, "豚肉と玉ねぎの生姜焼き",
                        "残りの豚こま肉と玉ねぎを使い切る定番おかず",
                        List.of("豚こま肉", "玉ねぎ"), List.of("生姜", "みりん"),
                        List.of("豚こま肉に下味をつける", "玉ねぎと一緒に炒める", "生姜だれを絡めて仕上げる")),
                new DayMenu(3, "野菜たっぷり味噌汁と卵焼き",
                        "余り野菜をまとめて使える和食の組み合わせ",
                        List.of("卵", "玉ねぎ", "にんじん", "キャベツ"), List.of("味噌", "だし"),
                        List.of("野菜を食べやすい大きさに切る", "だしで煮て味噌を溶き入れる", "卵焼きを焼いて添える")),
                new DayMenu(4, "にんじんと卵のしりしり",
                        "日持ちするにんじんと卵で作る副菜中心の献立",
                        List.of("にんじん", "卵"), List.of("ツナ缶"),
                        List.of("にんじんを千切りにする", "ツナと炒める", "溶き卵を絡める")),
                new DayMenu(5, "玉ねぎとにんじんのカレー",
                        "根菜を使い切る、買い足し最小のカレー",
                        List.of("玉ねぎ", "にんじん"), List.of("カレールー", "鶏もも肉"),
                        List.of("玉ねぎとにんじんを炒める", "水を加えて煮る", "ルーを溶かして仕上げる")),
                new DayMenu(6, "キャベツと卵のお好み焼き風",
                        "残ったキャベツと卵を無駄なく使う粉もの",
                        List.of("キャベツ", "卵"), List.of("小麦粉", "ソース"),
                        List.of("キャベツを千切りにする", "卵と小麦粉を混ぜて焼く", "ソースをかける")),
                new DayMenu(7, "余り野菜のスープ",
                        "週の最後に残り野菜を全部入れて使い切るスープ",
                        List.of("玉ねぎ", "にんじん", "キャベツ"), List.of("コンソメ"),
                        List.of("野菜を切る", "コンソメで煮る", "塩こしょうで味を整える")));
        return new WeeklyMenuResponse(
                List.of("卵", "キャベツ", "豚こま肉", "玉ねぎ", "にんじん"),
                days,
                WeeklyMenuResponse.aggregateShoppingList(days));
    }
}
