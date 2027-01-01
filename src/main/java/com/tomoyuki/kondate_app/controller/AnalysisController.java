package com.tomoyuki.kondate_app.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;
import com.tomoyuki.kondate_app.dto.ImageInput;
import com.tomoyuki.kondate_app.dto.WeeklyMenuResponse;
import com.tomoyuki.kondate_app.service.RecipeAnalysisService;

/**
 * 冷蔵庫写真の解析API。ログインなし・保存なしのステートレス構成。
 *
 * <p>簡易キー（X-App-Key）と回数制限によるAPI保護は
 * {@code AnalysisProtectionFilter} が担う。
 */
@RestController
@RequestMapping("/api/analyses")
public class AnalysisController {

    private final RecipeAnalysisService recipeAnalysisService;

    public AnalysisController(RecipeAnalysisService recipeAnalysisService) {
        this.recipeAnalysisService = recipeAnalysisService;
    }

    /** 1回の解析で受け付ける写真の上限（冷蔵室・野菜室・冷凍室など想定）。 */
    static final int MAX_IMAGES = 5;

    /**
     * 写真を受け取って解析する。フィールド名 {@code image} で複数枚送れる
     * （1枚だけ送る従来の送り方もそのまま使える）。
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnalysisResponse analyze(
            @RequestParam(value = "image", required = false) List<MultipartFile> images) {
        return recipeAnalysisService.analyze(toInputs(images));
    }

    /**
     * 1週間分の夜ご飯献立。写真の送り方は解析APIと同じ（複数枚可・最大5枚）。
     * 簡易キーと回数制限は写真解析と同じ枠で数える（AnalysisProtectionFilter）。
     */
    @PostMapping(value = "/weekly", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public WeeklyMenuResponse analyzeWeekly(
            @RequestParam(value = "image", required = false) List<MultipartFile> images) {
        return recipeAnalysisService.analyzeWeekly(toInputs(images));
    }

    /** アップロードされた写真を検証して解析用入力に変換する。 */
    private List<ImageInput> toInputs(List<MultipartFile> images) {
        if (images == null || images.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "画像ファイルが空です");
        }
        if (images.size() > MAX_IMAGES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "写真は" + MAX_IMAGES + "枚までです");
        }
        List<ImageInput> inputs = new ArrayList<>();
        for (MultipartFile image : images) {
            if (image == null || image.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "画像ファイルが空です");
            }
            String contentType = image.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "画像ファイルを指定してください");
            }
            try {
                inputs.add(new ImageInput(image.getBytes(), contentType));
            } catch (IOException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "画像を読み取れませんでした", e);
            }
        }
        return inputs;
    }
}
