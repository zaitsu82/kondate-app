package com.tomoyuki.kondate_app.dto;

/**
 * 解析に渡す画像1枚分。写真は保存せず、解析に使ったら破棄する。
 *
 * @param bytes       画像のバイト列
 * @param contentType 画像のContent-Type（例: image/jpeg）
 */
public record ImageInput(byte[] bytes, String contentType) {
}
