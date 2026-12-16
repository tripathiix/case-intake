package com.caseintake.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.time.Duration;

/** Paths and model settings, from application.properties, the environment or the command line. */
@ConfigurationProperties(prefix = "caseintake")
public record AppProperties(Path catalog, Path documents, Path out, Path fixtures, Path reviews, Llm llm) {

    /**
     * @param provider    which client to use: gemini, or openai for any OpenAI-compatible endpoint
     * @param model       the provider's model name
     * @param apiKey      read from the environment; never written anywhere
     * @param baseUrl     the provider's API root
     * @param minInterval minimum time between two requests, to stay under a requests-per-minute limit
     * @param maxRetries  retries after a rate limit or server error
     * @param timeout     per-request timeout
     */
    public record Llm(String provider, String model, String apiKey, String baseUrl,
                      Duration minInterval, int maxRetries, Duration timeout) {}
}
