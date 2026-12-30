package com.tomoyuki.kondate_app.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * モック実装。AIは使わず、行分割＋分量らしい行を落とす簡易ルールで材料名を残す。
 *
 * <p>本番（Gemini）ほどの精度はないが、ローカル開発とテストで
 * 貼り付け→リスト追加の流れを確認できるようにするためのもの。
 */
@Service
@ConditionalOnProperty(name = "app.analysis.provider", havingValue = "mock", matchIfMissing = true)
public class MockIngredientExtractionService implements IngredientExtractionService {

    /** 「大１」「200〜250CC」「１個」「適量」「2人分」など、分量だけの行。 */
    private static final Pattern AMOUNT_ONLY = Pattern.compile(
            "^(大さじ|小さじ|大|小)?[0-9０-９一二三四五六七八九十半/／.．〜~\\-]*"
                    + "(g|ｇ|kg|ml|ｍｌ|cc|CC|ＣＣ|個|本|枚|束|袋|缶|パック|片|かけ|玉|株|房|尾|切れ|人分)?$");
    private static final Set<String> AMOUNT_WORDS = Set.of("適量", "少々", "ひとつまみ", "お好みで");
    private static final Set<String> HEADINGS = Set.of("材料", "材料名", "分量");

    @Override
    public List<String> extract(String text) {
        Set<String> ingredients = new LinkedHashSet<>();
        for (String rawLine : text.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || HEADINGS.contains(line) || AMOUNT_WORDS.contains(line)) {
                continue;
            }
            if (AMOUNT_ONLY.matcher(line).matches() && line.matches(".*[0-9０-９].*")) {
                continue;
            }
            // 「鶏もも肉 300g」のように同じ行に分量が続く場合は、分量の手前までを材料名とする
            String name = line.split("[\\s　]+(?=[0-9０-９大小さじ適量少々])")[0].trim();
            if (!name.isEmpty()) {
                ingredients.add(name);
            }
        }
        return new ArrayList<>(ingredients);
    }
}
