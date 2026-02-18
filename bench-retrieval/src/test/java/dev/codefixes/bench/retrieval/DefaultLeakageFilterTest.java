package dev.codefixes.bench.retrieval;

import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.LineSpan;
import dev.codefixes.bench.core.model.MaskingRecord;
import dev.codefixes.bench.core.model.ProjectFingerprint;
import dev.codefixes.bench.core.model.RetrievalCandidate;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultLeakageFilterTest {
    @Test
    void detectsSameFileOverlapLeakage() {
        DefaultLeakageFilter filter = new DefaultLeakageFilter();

        MaskingRecord masking = new MaskingRecord(
                "s1", "fp", "ifp", "p", new ProjectFingerprint(null, false, null, "x"), "src/A.java",
                new LineSpan(10, 10), BlobRef.sha256("a"), BlobRef.sha256("b"), Map.of(), BlobRef.sha256("c")
        );

        RetrievalCandidate candidate = new RetrievalCandidate(
                "d1", 1, 1.0, BlobRef.sha256("t"), Map.of("file_path", "src/A.java", "start_line", 10, "end_line", 12)
        );

        assertThat(filter.evaluate(masking, candidate, "anything", "gold").leak()).isTrue();
    }
}
