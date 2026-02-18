package dev.codefixes.bench.llm;

import dev.codefixes.bench.core.config.RunConfig;
import dev.codefixes.bench.core.plugin.spi.CandidateExtractor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DefaultCandidateExtractor implements CandidateExtractor {
    private static final Pattern JAVA_FENCED = Pattern.compile("```java\\s*(.*?)```", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    private final RunConfig.ExtractionRules rules;

    public DefaultCandidateExtractor(RunConfig.ExtractionRules rules) {
        this.rules = rules;
    }

    @Override
    public String id() {
        return "default-candidate-extractor";
    }

    @Override
    public String extractFixedLine(String response) {
        if (response == null || response.isBlank()) {
            return "";
        }

        if (rules.preferJavaCodeBlock) {
            Matcher matcher = JAVA_FENCED.matcher(response);
            if (matcher.find()) {
                String block = matcher.group(1);
                for (String line : block.split("\\R")) {
                    if (!line.trim().isBlank()) {
                        return line.trim();
                    }
                }
            }
        }

        if (rules.fallbackRegex != null && !rules.fallbackRegex.isBlank()) {
            Matcher matcher = Pattern.compile(rules.fallbackRegex, Pattern.MULTILINE).matcher(response);
            if (matcher.find()) {
                String candidate = matcher.group(1) != null ? matcher.group(1) : matcher.group();
                if (candidate != null && !candidate.isBlank()) {
                    return candidate.trim();
                }
            }
        }

        if (rules.fallbackFirstLine) {
            String[] lines = response.split("\\R");
            if (lines.length > 0) {
                return lines[0].trim();
            }
        }
        return response.trim();
    }
}
