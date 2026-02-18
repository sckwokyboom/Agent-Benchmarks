package dev.codefixes.bench.metrics;

import com.google.googlejavaformat.java.Formatter;
import dev.codefixes.bench.core.config.RunConfig;

public class TextNormalizer {
    private final RunConfig.Normalization config;

    public TextNormalizer(RunConfig.Normalization config) {
        this.config = config;
    }

    public String normalizeLine(String line) {
        if (line == null) {
            return "";
        }
        String value = line;
        if (config.aggressiveTrim) {
            value = value.trim();
        }
        if (config.normalizeWhitespace) {
            value = value.replaceAll("\\s+", " ").trim();
        }
        if (config.googleJavaFormat) {
            value = formatAsSnippet(value);
        }
        return value;
    }

    private String formatAsSnippet(String line) {
        String statement = line.endsWith(";") ? line : line + ";";
        String wrapped = "class __Fmt { void m() { " + statement + " } }";
        try {
            String formatted = new Formatter().formatSource(wrapped);
            int start = formatted.indexOf("{", formatted.indexOf("void m()"));
            int end = formatted.indexOf("}", start);
            if (start > 0 && end > start) {
                String body = formatted.substring(start + 1, end).trim();
                String[] lines = body.split("\\R");
                if (lines.length > 0) {
                    return lines[0].trim();
                }
            }
        } catch (Exception ignored) {
        }
        return line;
    }
}
