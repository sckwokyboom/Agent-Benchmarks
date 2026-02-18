package dev.codefixes.bench.core.plugin.spi;

import dev.codefixes.bench.core.model.MaskingRecord;
import dev.codefixes.bench.core.model.RetrievalCandidate;

public interface LeakageFilter {
    String id();

    FilterResult evaluate(MaskingRecord maskingRecord, RetrievalCandidate candidate, String candidateText, String goldTarget);

    record FilterResult(boolean leak, String reason) {
    }
}
