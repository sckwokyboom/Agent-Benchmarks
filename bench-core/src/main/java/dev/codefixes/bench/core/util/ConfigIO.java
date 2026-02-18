package dev.codefixes.bench.core.util;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import dev.codefixes.bench.core.config.RunConfig;
import dev.codefixes.bench.core.errors.ConfigValidationException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

public final class ConfigIO {
    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory())
            .findAndRegisterModules()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private ConfigIO() {
    }

    public static RunConfig load(Path configPath) {
        Path normalized = configPath.toAbsolutePath().normalize();
        return load(normalized, normalized.getParent());
    }

    public static RunConfig load(Path configPath, Path configBaseDir) {
        try {
            Path normalized = configPath.toAbsolutePath().normalize();
            Path baseDir = configBaseDir == null ? normalized.getParent() : configBaseDir.toAbsolutePath().normalize();
            RunConfig config = YAML_MAPPER.readValue(normalized.toFile(), RunConfig.class);
            resolveRelativePaths(config, baseDir);
            Set<ConstraintViolation<RunConfig>> violations = VALIDATOR.validate(config);
            if (!violations.isEmpty()) {
                StringBuilder sb = new StringBuilder("Config validation failed:\n");
                for (ConstraintViolation<RunConfig> violation : violations) {
                    sb.append(" - ").append(violation.getPropertyPath()).append(": ").append(violation.getMessage()).append('\n');
                }
                throw new ConfigValidationException(sb.toString());
            }
            config.validateInvariants();
            return config;
        } catch (IOException e) {
            throw new ConfigValidationException("Failed to read config: " + e.getMessage());
        }
    }

    private static void resolveRelativePaths(RunConfig config, Path configBaseDir) {
        if (config == null || configBaseDir == null) {
            return;
        }
        config.dataset.projectPath = resolveRelative(config.dataset.projectPath, configBaseDir);
        config.execution.outputDir = resolveRelative(config.execution.outputDir, configBaseDir);
    }

    private static String resolveRelative(String raw, Path baseDir) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        Path input = Path.of(raw);
        if (input.isAbsolute()) {
            return input.normalize().toString();
        }
        return baseDir.resolve(input).normalize().toString();
    }

    public static void save(Path path, RunConfig config) {
        try {
            YAML_MAPPER.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), config);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write config", e);
        }
    }

    public static ObjectMapper yamlMapper() {
        return YAML_MAPPER;
    }
}
