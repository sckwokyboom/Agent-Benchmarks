package dev.codefixes.bench.llm;

import dev.codefixes.bench.core.config.RunConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultCandidateExtractorTest {
    @Test
    void extractsFromJavaCodeBlock() {
        RunConfig.ExtractionRules rules = new RunConfig.ExtractionRules();
        DefaultCandidateExtractor extractor = new DefaultCandidateExtractor(rules);

        String response = "Some text\\n```java\\nfoo(bar, baz);\\n```";
        assertThat(extractor.extractFixedLine(response)).isEqualTo("foo(bar, baz);");
    }
}
