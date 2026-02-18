package dev.codefixes.bench.cli.config;

import dev.codefixes.bench.runner.BenchmarkRunnerService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CliBeans {
    @Bean
    public BenchmarkRunnerService benchmarkRunnerService() {
        return new BenchmarkRunnerService();
    }
}
