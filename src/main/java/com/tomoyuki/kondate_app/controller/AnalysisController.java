package com.tomoyuki.kondate_app.controller;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.tomoyuki.kondate_app.dto.AnalysisResponse;
import com.tomoyuki.kondate_app.service.RecipeAnalysisService;

/**
 * 冷蔵庫写真の解析API。ログインなし・保存なしのステートレス構成。
 *
 * <p>簡易キー（X-App-Key）と回数制限によるAPI保護は、AI実接続（W4）の
 * 前にここへ足す。W3骨格ではモック応答で疎通確認までを行う。
 */
@RestController
@RequestMapping("/api/analyses")
public class AnalysisController {

    private final RecipeAnalysisService recipeAnalysisService;

    public AnalysisController(RecipeAnalysisService recipeAnalysisService) {
        this.recipeAnalysisService = recipeAnalysisService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnalysisResponse analyze(@RequestParam("image") MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "画像ファイルが空です");
        }
        String contentType = image.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "画像ファイルを指定してください");
        }
        try {
            return recipeAnalysisService.analyze(image.getBytes(), contentType);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "画像を読み取れませんでした", e);
        }
    }
}
