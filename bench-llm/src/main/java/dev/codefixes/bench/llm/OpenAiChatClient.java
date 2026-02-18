package dev.codefixes.bench.llm;

import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;

public class OpenAiChatClient {
    private final WebClient webClient;

    public OpenAiChatClient(String endpoint) {
        this.webClient = WebClient.builder()
                .baseUrl(normalizeBase(endpoint))
                .build();
    }

    public String chatCompletions(Map<String, Object> payload, Duration timeout) {
        return webClient.post()
                .uri(normalizePath())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(timeout)
                .onErrorResume(throwable -> Mono.error(new IllegalStateException("LLM request failed: " + throwable.getMessage(), throwable)))
                .block();
    }

    private String normalizeBase(String endpoint) {
        if (endpoint.endsWith("/v1/chat/completions")) {
            return endpoint.substring(0, endpoint.length() - "/v1/chat/completions".length());
        }
        return endpoint;
    }

    private String normalizePath() {
        return "/v1/chat/completions";
    }
}
