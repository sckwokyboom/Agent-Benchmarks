package dev.codefixes.bench.llm;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.codefixes.bench.core.model.AugmentationBlock;
import dev.codefixes.bench.core.model.AugmentationRecord;
import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.GenerationCandidate;
import dev.codefixes.bench.core.model.GenerationError;
import dev.codefixes.bench.core.model.GenerationRecord;
import dev.codefixes.bench.core.pipeline.StageContext;
import dev.codefixes.bench.core.plugin.spi.CandidateExtractor;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.io.artifact.ArtifactWriter;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class GenerationProcessor {
    private final ObjectMapper mapper;

    public GenerationProcessor(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public void process(List<AugmentationRecord> batch,
                        StageContext context,
                        String stageConfigFingerprint,
                        ArtifactWriter<GenerationRecord> writer) throws Exception {
        int concurrency = context.runConfig().generation.generationConcurrency;
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        try {
            OpenAiChatClient client = new OpenAiChatClient(context.runConfig().generation.endpoint);
            CandidateExtractor extractor = new DefaultCandidateExtractor(context.runConfig().generation.extractionRules);

            List<Future<GenerationRecord>> futures = new ArrayList<>();
            for (AugmentationRecord record : batch) {
                futures.add(pool.submit(buildTask(record, context, stageConfigFingerprint, client, extractor)));
            }

            for (Future<GenerationRecord> future : futures) {
                writer.write(future.get());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private Callable<GenerationRecord> buildTask(AugmentationRecord input,
                                                 StageContext context,
                                                 String stageConfigFingerprint,
                                                 OpenAiChatClient client,
                                                 CandidateExtractor extractor) {
        return () -> {
            String maskedContext = new String(context.blobGateway().get(input.maskedContextRef()), StandardCharsets.UTF_8);
            StringBuilder userPrompt = new StringBuilder();
            userPrompt.append("Fix the broken Java line. Return only one fixed Java line.\n\n");
            userPrompt.append("Masked context:\n").append(maskedContext).append("\n\n");

            for (AugmentationBlock block : input.blocks()) {
                String content = new String(context.blobGateway().get(block.contentRef()), StandardCharsets.UTF_8);
                userPrompt.append("[").append(block.type()).append("]\n").append(content).append("\n\n");
            }

            List<Map<String, String>> messages = List.of(
                    Map.of("role", "system", "content", "You are a Java code repair assistant."),
                    Map.of("role", "user", "content", userPrompt.toString())
            );

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", context.runConfig().generation.model);
            payload.put("messages", messages);
            payload.putAll(context.runConfig().generation.decodingParams);

            byte[] requestBytes = mapper.writeValueAsBytes(payload);
            BlobRef requestRef = context.blobGateway().put(requestBytes);

            List<GenerationCandidate> candidates = new ArrayList<>();
            List<GenerationError> errors = new ArrayList<>();

            String responseBody = null;
            long latencyMs = 0;
            for (int attempt = 0; attempt <= context.runConfig().generation.retries; attempt++) {
                long start = System.nanoTime();
                try {
                    responseBody = client.chatCompletions(payload, Duration.ofSeconds(context.runConfig().generation.timeoutSeconds));
                    latencyMs = (System.nanoTime() - start) / 1_000_000;
                    break;
                } catch (Exception ex) {
                    boolean retryable = attempt < context.runConfig().generation.retries;
                    errors.add(new GenerationError(ex.getMessage(), ex.getClass().getSimpleName(), retryable));
                    if (!retryable) {
                        break;
                    }
                    try {
                        Thread.sleep((long) context.runConfig().generation.retryBackoffMs * (attempt + 1));
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }

            if (responseBody != null) {
                Map<String, Object> response = mapper.readValue(responseBody, new TypeReference<>() {
                });
                Map<String, Object> usage = response.get("usage") instanceof Map<?, ?> usageMap
                        ? (Map<String, Object>) usageMap
                        : Map.of();

                Object choicesObj = response.get("choices");
                if (choicesObj instanceof List<?> choices) {
                    int idx = 0;
                    for (Object obj : choices) {
                        if (!(obj instanceof Map<?, ?> choiceMap)) {
                            continue;
                        }
                        Map<String, Object> choice = (Map<String, Object>) choiceMap;
                        Map<String, Object> message = choice.get("message") instanceof Map<?, ?> m
                                ? (Map<String, Object>) m
                                : Map.of();
                        String rawText = String.valueOf(message.getOrDefault("content", ""));
                        String fixed = extractor.extractFixedLine(rawText);

                        BlobRef rawRef = context.blobGateway().put(rawText.getBytes(StandardCharsets.UTF_8));
                        BlobRef fixedRef = context.blobGateway().put(fixed.getBytes(StandardCharsets.UTF_8));

                        candidates.add(new GenerationCandidate(
                                "cand-" + idx,
                                rawRef,
                                fixedRef,
                                String.valueOf(choice.getOrDefault("finish_reason", "unknown")),
                                usage,
                                latencyMs
                        ));
                        idx++;
                    }
                }
            }

            String inputFingerprint = HashUtils.sha256Hex(input.sampleId() + "|" + input.maskedContextRef() + "|" + input.blocks().size());
            return new GenerationRecord(
                    input.sampleId(),
                    stageConfigFingerprint,
                    inputFingerprint,
                    input.projectId(),
                    input.projectFingerprint(),
                    input.filePath(),
                    input.lineSpan(),
                    input.goldTargetRef(),
                    context.runConfig().generation.endpoint,
                    context.runConfig().generation.model,
                    requestRef,
                    context.runConfig().generation.decodingParams,
                    candidates,
                    errors
            );
        };
    }
}
