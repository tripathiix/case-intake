package com.caseintake.llm;

import com.caseintake.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/** Chooses the client from configuration: switching provider is a configuration change, not a code change. */
@Component
public class LlmClientFactory {

    private final AppProperties properties;
    private final ObjectMapper mapper;

    public LlmClientFactory(AppProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
    }

    public FixtureStore fixtures() {
        return new FixtureStore(properties.fixtures(), mapper);
    }

    /** Replays recorded exchanges; never touches the network. */
    public LlmClient replay() {
        return new ReplayLlmClient(fixtures());
    }

    /** Calls the configured provider and records every exchange. */
    public LlmClient live() {
        AppProperties.Llm llm = properties.llm();
        LlmClient client = switch (llm.provider()) {
            case GeminiClient.PROVIDER -> new GeminiClient(llm, mapper);
            case OpenAiCompatibleClient.PROVIDER -> new OpenAiCompatibleClient(llm, mapper);
            default -> throw new LlmException("Unknown caseintake.llm.provider '" + llm.provider()
                    + "'; expected " + GeminiClient.PROVIDER + " or " + OpenAiCompatibleClient.PROVIDER);
        };
        return new RecordingLlmClient(client, fixtures());
    }
}
