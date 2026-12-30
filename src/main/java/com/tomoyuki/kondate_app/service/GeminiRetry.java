package com.tomoyuki.kondate_app.service;

import java.time.Duration;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Gemini API呼び出しのリトライ。混雑（503）とレート制限（429）は一時的なことが多いため、
 * 指数バックオフで待って再試行する。それ以外のエラーは従来通り502にする。
 *
 * <p>写真解析と材料抽出の両方で使う。待機時間は設定で変えられ、
 * テストでは短く（ほぼ0に）して待たずに検証できる。
 */
final class GeminiRetry {

    /** Retry-After が長すぎても画面で待ち続けないよう上限を設ける。 */
    private static final Duration MAX_WAIT = Duration.ofSeconds(10);

    private GeminiRetry() {
    }

    /**
     * @param call           Geminiへの1回の呼び出し（レスポンスボディを返す）
     * @param maxRetries     再試行の上限回数（初回を含めると最大 maxRetries + 1 回呼ぶ）
     * @param initialBackoff 最初の待機時間。以降は2倍ずつ延びる
     * @param failureMessage 最終的に失敗したときに返す502のメッセージ
     */
    static String execute(Supplier<String> call, int maxRetries, Duration initialBackoff,
            String failureMessage, Logger log) {
        for (int attempt = 0; ; attempt++) {
            try {
                return call.get();
            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                boolean retryable = status == HttpStatus.TOO_MANY_REQUESTS.value()
                        || status == HttpStatus.SERVICE_UNAVAILABLE.value();
                if (!retryable || attempt >= maxRetries) {
                    // APIキーはヘッダーで送っているため、ステータスとボディだけ出しても漏れない
                    log.error("Gemini APIがエラーを返しました: status={}, body={}",
                            e.getStatusCode(), e.getResponseBodyAsString());
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, failureMessage, e);
                }
                Duration wait = waitBeforeRetry(e, initialBackoff, attempt);
                log.warn("Gemini APIが{}を返しました。{}ms待って再試行します（{}/{}）",
                        e.getStatusCode(), wait.toMillis(), attempt + 1, maxRetries);
                sleep(wait, failureMessage, e);
            } catch (RestClientException e) {
                log.error("Gemini APIへの接続に失敗しました", e);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, failureMessage, e);
            }
        }
    }

    /** 指数バックオフ。Retry-After（秒）があればそちらを優先し、上限で頭打ちにする。 */
    private static Duration waitBeforeRetry(RestClientResponseException e,
            Duration initialBackoff, int attempt) {
        Duration wait = initialBackoff.multipliedBy(1L << attempt);
        HttpHeaders headers = e.getResponseHeaders();
        String retryAfter = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
        if (retryAfter != null) {
            try {
                Duration fromHeader = Duration.ofSeconds(Long.parseLong(retryAfter.trim()));
                if (fromHeader.compareTo(wait) > 0) {
                    wait = fromHeader;
                }
            } catch (NumberFormatException ignored) {
                // HTTP-date形式などは読まず、バックオフの待機時間を使う
            }
        }
        return wait.compareTo(MAX_WAIT) > 0 ? MAX_WAIT : wait;
    }

    private static void sleep(Duration wait, String failureMessage, Throwable cause) {
        if (wait.isZero() || wait.isNegative()) {
            return;
        }
        try {
            Thread.sleep(wait.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, failureMessage, cause);
        }
    }
}
