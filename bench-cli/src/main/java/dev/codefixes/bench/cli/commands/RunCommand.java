package dev.codefixes.bench.cli.commands;

import dev.codefixes.bench.cli.util.CliPathResolver;
import dev.codefixes.bench.core.model.RunManifest;
import dev.codefixes.bench.core.model.StageName;
import dev.codefixes.bench.runner.BenchmarkRunnerService;
import dev.codefixes.bench.runner.RunnerOptions;
import org.springframework.stereotype.Component;
import picocli.CommandLine;

import java.nio.file.Path;

@Component
@CommandLine.Command(name = "run", description = "Run benchmark pipeline")
public class RunCommand implements Runnable {
    @CommandLine.Option(names = "--config", required = true, description = "Path to run_config.yaml")
    String config;

    @CommandLine.Option(names = "--resume", defaultValue = "false")
    boolean resume;

    @CommandLine.Option(names = "--start-from-stage")
    StageName startFromStage;

    @CommandLine.Option(names = "--reuse-from-run")
    String reuseFromRun;

    @CommandLine.Option(names = "--run-id")
    String runId;

    private final BenchmarkRunnerService runnerService;

    public RunCommand(BenchmarkRunnerService runnerService) {
        this.runnerService = runnerService;
    }

    @Override
    public void run() {
        Path resolvedConfig = null;
        try {
            resolvedConfig = CliPathResolver.resolveConfigPath(config);
            RunManifest manifest = runnerService.run(resolvedConfig, new RunnerOptions(resume, startFromStage, reuseFromRun, runId));
            System.out.println("Config path: " + resolvedConfig.toAbsolutePath().normalize());
            System.out.println("Run completed: " + manifest.runId());
            System.out.println("Run fingerprint: " + manifest.runFingerprint());
        } catch (CliPathResolver.PathResolutionException e) {
            throw new CommandLine.ExecutionException(new CommandLine(this), e.getMessage(), e);
        } catch (Exception e) {
            String resolvedText = resolvedConfig == null ? "<unresolved>" : resolvedConfig.toAbsolutePath().normalize().toString();
            throw new CommandLine.ExecutionException(
                    new CommandLine(this),
                    "Run failed (config raw='" + config + "', resolved='" + resolvedText + "'): " + e.getMessage(),
                    e
            );
        }
    }
}
