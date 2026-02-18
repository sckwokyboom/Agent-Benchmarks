package dev.codefixes.bench.cli.commands;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.codefixes.bench.cli.util.CliPathResolver;
import dev.codefixes.bench.core.model.RunManifest;
import dev.codefixes.bench.core.util.JsonMappers;
import org.springframework.stereotype.Component;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
@CommandLine.Command(name = "inspect-run", description = "Inspect run manifest")
public class InspectRunCommand implements Runnable {
    @CommandLine.Option(names = "--run-id", required = true)
    String runId;

    @CommandLine.Option(names = "--output-dir", defaultValue = "runs")
    String outputDir;

    @Override
    public void run() {
        try {
            ObjectMapper mapper = JsonMappers.json();
            List<Path> outputCandidates = CliPathResolver.resolveOutputDirCandidates(outputDir);
            List<Path> tried = new ArrayList<>();

            Path manifestPath = null;
            for (Path base : outputCandidates) {
                Path candidate = base.resolve(runId).resolve("run_manifest.json").toAbsolutePath().normalize();
                tried.add(candidate);
                if (Files.isRegularFile(candidate)) {
                    manifestPath = candidate;
                    break;
                }
            }

            if (manifestPath == null) {
                StringBuilder sb = new StringBuilder();
                sb.append("Manifest not found for run_id='").append(runId).append("'. Checked:\n");
                for (Path p : tried) {
                    sb.append(" - ").append(p).append('\n');
                }
                throw new CommandLine.ExecutionException(new CommandLine(this), sb.toString().trim());
            }

            RunManifest manifest = mapper.readValue(manifestPath.toFile(), RunManifest.class);
            System.out.println("manifest_path=" + manifestPath);
            System.out.println("run_id=" + manifest.runId());
            System.out.println("run_fingerprint=" + manifest.runFingerprint());
            System.out.println("created_at=" + manifest.createdAt());
            System.out.println("stage_summaries=");
            manifest.stageSummaries().forEach((k, v) -> System.out.println(" - " + k + ": " + v));
        } catch (CommandLine.ExecutionException e) {
            throw e;
        } catch (Exception e) {
            throw new CommandLine.ExecutionException(new CommandLine(this), "Inspect failed: " + e.getMessage(), e);
        }
    }
}
