package com.tomoyuki.kondate_app.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.tomoyuki.kondate_app.dto.IngredientExtractRequest;
import com.tomoyuki.kondate_app.dto.IngredientExtractResponse;
import com.tomoyuki.kondate_app.service.IngredientExtractionService;

/**
 * 材料抽出API。クックパッド等の材料欄をコピーしたテキストから材料名だけを返す。
 * ログインなし・保存なしのステートレス構成。
 *
 * <p>簡易キー（X-App-Key）と回数制限によるAPI保護は
 * {@code AnalysisProtectionFilter} が担う（写真解析とは別枠の上限）。
 */
@RestController
@RequestMapping("/api/ingredients/extract")
public class IngredientExtractController {

    /** 貼り付けテキストの上限。材料欄のコピーは通常これよりずっと短い。 */
    static final int MAX_TEXT_LENGTH = 10_000;

    private final IngredientExtractionService ingredientExtractionService;

    public IngredientExtractController(IngredientExtractionService ingredientExtractionService) {
        this.ingredientExtractionService = ingredientExtractionService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public IngredientExtractResponse extract(@RequestBody(required = false) IngredientExtractRequest request) {
        if (request == null || request.text() == null || request.text().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "材料テキストが空です");
        }
        if (request.text().length() > MAX_TEXT_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "材料テキストが長すぎます（" + MAX_TEXT_LENGTH + "文字まで）");
        }
        return new IngredientExtractResponse(ingredientExtractionService.extract(request.text()));
    }
}
