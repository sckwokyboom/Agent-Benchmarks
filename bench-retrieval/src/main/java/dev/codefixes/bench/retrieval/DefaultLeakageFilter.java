package dev.codefixes.bench.retrieval;

import dev.codefixes.bench.core.model.LineSpan;
import dev.codefixes.bench.core.model.MaskingRecord;
import dev.codefixes.bench.core.model.RetrievalCandidate;
import dev.codefixes.bench.core.plugin.spi.LeakageFilter;

public class DefaultLeakageFilter implements LeakageFilter {
    @Override
    public String id() {
        return "default-leakage-filter";
    }

    @Override
    public FilterResult evaluate(MaskingRecord maskingRecord, RetrievalCandidate candidate, String candidateText, String goldTarget) {
        Object fileObj = candidate.metadata().get("file_path");
        Object startObj = candidate.metadata().get("start_line");
        Object endObj = candidate.metadata().get("end_line");
        if (fileObj != null && startObj != null && endObj != null) {
            String file = String.valueOf(fileObj);
            int start = Integer.parseInt(String.valueOf(startObj));
            int end = Integer.parseInt(String.valueOf(endObj));
            if (file.equals(maskingRecord.filePath()) && maskingRecord.lineSpan().overlaps(new LineSpan(start, end))) {
                return new FilterResult(true, "same_file_span_overlap");
            }
        }

        String normalizedCandidate = normalize(candidateText);
        String normalizedGold = normalize(goldTarget);
        if (!normalizedGold.isBlank() && normalizedCandidate.contains(normalizedGold)) {
            return new FilterResult(true, "contains_gold_line");
        }

        return new FilterResult(false, "");
    }

    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("\\s+", " ").trim();
    }
}
