package dev.codefixes.bench.cli.commands;

import dev.codefixes.bench.cli.util.CliPathResolver;
import dev.codefixes.bench.core.config.RunConfig;
import dev.codefixes.bench.core.util.ConfigIO;
import org.springframework.stereotype.Component;
import picocli.CommandLine;

import java.nio.file.Path;

@Component
@CommandLine.Command(name = "validate-config", description = "Validate run config")
public class ValidateConfigCommand implements Runnable {
    @CommandLine.Option(names = "--config", required = true)
    String config;

    @Override
    public void run() {
        try {
            Path resolvedConfig = CliPathResolver.resolveConfigPath(config);
            RunConfig loaded = ConfigIO.load(resolvedConfig);
            loaded.validateInvariants();
            System.out.println("Config is valid: " + resolvedConfig.toAbsolutePath().normalize());
        } catch (Exception e) {
            throw new CommandLine.ExecutionException(new CommandLine(this), "Config validation failed: " + e.getMessage(), e);
        }
    }
}
