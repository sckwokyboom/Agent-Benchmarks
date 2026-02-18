package dev.codefixes.bench.cli.commands;

import org.springframework.stereotype.Component;
import picocli.CommandLine;

@Component
@CommandLine.Command(
        name = "bench",
        mixinStandardHelpOptions = true,
        description = "CodeFixes benchmark CLI",
        subcommands = {
                RunCommand.class,
                InspectRunCommand.class,
                ValidateConfigCommand.class
        }
)
public class BenchCommand implements Runnable {
    @Override
    public void run() {
        CommandLine.usage(this, System.out);
    }
}
