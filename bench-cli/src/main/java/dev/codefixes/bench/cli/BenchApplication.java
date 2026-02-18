package dev.codefixes.bench.cli;

import dev.codefixes.bench.cli.commands.BenchCommand;
import org.springframework.context.ApplicationContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import picocli.CommandLine;
import picocli.spring.PicocliSpringFactory;

@SpringBootApplication
public class BenchApplication implements CommandLineRunner {
    private final BenchCommand benchCommand;
    private final ApplicationContext applicationContext;

    @Autowired
    public BenchApplication(BenchCommand benchCommand, ApplicationContext applicationContext) {
        this.benchCommand = benchCommand;
        this.applicationContext = applicationContext;
    }

    public static void main(String[] args) {
        SpringApplication.run(BenchApplication.class, args);
    }

    @Override
    public void run(String... args) {
        int exitCode = new CommandLine(benchCommand, new PicocliSpringFactory(applicationContext)).execute(args);
        System.exit(exitCode);
    }
}
