package com.caseintake.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sends requests to a model provider within its rate limits.
 * <ul>
 *   <li>Waits at least {@code minInterval} between requests (requests-per-minute limits).</li>
 *   <li>Retries 429 and 5xx responses and network errors with exponential backoff, honouring the provider's
 *       Retry-After header or retryDelay hint when it gives one.</li>
 *   <li>Stops at once on a daily quota: waiting minutes will not help, and the run should say so.</li>
 * </ul>
 */
public class RateLimitedHttp {

    private static final Logger log = LoggerFactory.getLogger(RateLimitedHttp.class);
    private static final Set<Integer> RETRYABLE = Set.of(429, 500, 502, 503, 504);
    private static final Pattern RETRY_DELAY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"(\\d+(?:\\.\\d+)?)s\"");
    private static final Pattern DAILY_QUOTA = Pattern.compile("PerDay", Pattern.CASE_INSENSITIVE);
    private static final Duration BASE_BACKOFF = Duration.ofSeconds(5);
    private static final Duration MAX_BACKOFF = Duration.ofMinutes(2);

    private final HttpClient http;
    private final Duration minInterval;
    private final int maxRetries;
    private Instant lastRequest = Instant.EPOCH;

    public RateLimitedHttp(Duration timeout, Duration minInterval, int maxRetries) {
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
        this.minInterval = minInterval;
        this.maxRetries = maxRetries;
    }

    public synchronized HttpResponse<String> send(HttpRequest request, String what) {
        for (int attempt = 0; ; attempt++) {
            pace();
            HttpResponse<String> response;
            try {
                response = http.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (IOException e) {
                if (attempt >= maxRetries) {
                    throw new LlmException(what + ": network error after " + (attempt + 1) + " attempts: " + e.getMessage(), e);
                }
                sleep(backoff(attempt), what + ": network error (" + e.getMessage() + ")");
                continue;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new LlmException(what + ": interrupted", e);
            }

            int status = response.statusCode();
            if (status / 100 == 2) {
                return response;
            }
            if (status == 429 && DAILY_QUOTA.matcher(response.body()).find()) {
                throw new LlmException(what + ": daily quota exhausted (HTTP 429). Try again tomorrow or switch model. " + brief(response.body()));
            }
            if (!RETRYABLE.contains(status) || attempt >= maxRetries) {
                throw new LlmException(what + ": HTTP " + status + " after " + (attempt + 1) + " attempt(s): " + brief(response.body()));
            }
            Duration wait = hintedDelay(response).orElse(backoff(attempt));
            sleep(wait, what + ": HTTP " + status);
        }
    }

    private void pace() {
        Duration since = Duration.between(lastRequest, Instant.now());
        if (since.compareTo(minInterval) < 0) {
            sleepQuietly(minInterval.minus(since));
        }
        lastRequest = Instant.now();
    }

    static Duration backoff(int attempt) {
        Duration d = BASE_BACKOFF.multipliedBy(1L << Math.min(attempt, 6));
        return d.compareTo(MAX_BACKOFF) > 0 ? MAX_BACKOFF : d;
    }

    static Optional<Duration> hintedDelay(HttpResponse<String> response) {
        Optional<String> header = response.headers().firstValue("Retry-After");
        if (header.isPresent()) {
            try {
                return Optional.of(Duration.ofSeconds(Long.parseLong(header.get().trim())));
            } catch (NumberFormatException ignored) {
                // An HTTP-date Retry-After: fall back to backoff.
            }
        }
        Matcher m = RETRY_DELAY.matcher(response.body());
        if (m.find()) {
            return Optional.of(Duration.ofMillis((long) (Double.parseDouble(m.group(1)) * 1000) + 1000));
        }
        return Optional.empty();
    }

    private static void sleep(Duration d, String reason) {
        log.warn("{}; retrying in {} s", reason, d.toSeconds());
        sleepQuietly(d);
    }

    private static void sleepQuietly(Duration d) {
        try {
            Thread.sleep(d.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("interrupted while waiting", e);
        }
    }

    private static String brief(String body) {
        String oneLine = body.replaceAll("\\s+", " ");
        return oneLine.length() > 400 ? oneLine.substring(0, 400) + "..." : oneLine;
    }
}
