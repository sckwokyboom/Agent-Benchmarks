package dev.codefixes.bench.retrieval;

import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.MaskingRecord;
import dev.codefixes.bench.core.model.RetrievalCandidate;
import dev.codefixes.bench.core.model.RetrievalRecord;
import dev.codefixes.bench.core.pipeline.StageContext;
import dev.codefixes.bench.core.plugin.spi.LeakageFilter;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.io.artifact.ArtifactWriter;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.FSDirectory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LuceneRetrievalProcessor {
    private final LeakageFilter leakageFilter;

    public LuceneRetrievalProcessor(LeakageFilter leakageFilter) {
        this.leakageFilter = leakageFilter;
    }

    public void process(List<MaskingRecord> batch,
                        StageContext context,
                        String stageConfigFingerprint,
                        Path indexDir,
                        ArtifactWriter<RetrievalRecord> writer) throws Exception {
        try (FSDirectory directory = FSDirectory.open(indexDir);
             DirectoryReader reader = DirectoryReader.open(directory)) {
            IndexSearcher searcher = new IndexSearcher(reader);
            QueryParser parser = new QueryParser("text", new StandardAnalyzer());

            for (MaskingRecord input : batch) {
                String queryText = new String(context.blobGateway().get(input.maskedContextRef()), StandardCharsets.UTF_8);
                String escaped = QueryParser.escape(queryText);
                if (escaped.isBlank()) {
                    escaped = "java";
                }

                Query query = parser.parse(escaped);
                TopDocs docs = searcher.search(query, context.runConfig().retrieval.topK * 3);

                String goldTarget = new String(context.blobGateway().get(input.goldTargetRef()), StandardCharsets.UTF_8);

                List<RetrievalCandidate> candidates = new ArrayList<>();
                int rank = 1;
                boolean leakDetected = false;
                int leakFiltered = 0;

                for (ScoreDoc scoreDoc : docs.scoreDocs) {
                    Document doc = searcher.doc(scoreDoc.doc);
                    String docId = doc.get("doc_id");
                    String docType = doc.get("doc_type");
                    String filePath = doc.get("file_path");
                    int start = doc.getField("start_line").numericValue().intValue();
                    int end = doc.getField("end_line").numericValue().intValue();
                    BlobRef textRef = BlobRef.fromString(doc.get("text_ref"));
                    String candidateText = new String(context.blobGateway().get(textRef), StandardCharsets.UTF_8);

                    Map<String, Object> metadata = new LinkedHashMap<>();
                    metadata.put("doc_type", docType);
                    metadata.put("file_path", filePath);
                    metadata.put("start_line", start);
                    metadata.put("end_line", end);

                    RetrievalCandidate candidate = new RetrievalCandidate(docId, rank, scoreDoc.score, textRef, metadata);
                    LeakageFilter.FilterResult filterResult = leakageFilter.evaluate(input, candidate, candidateText, goldTarget);
                    if (filterResult.leak()) {
                        leakDetected = true;
                        leakFiltered++;
                        continue;
                    }

                    candidates.add(candidate);
                    rank++;
                    if (candidates.size() >= context.runConfig().retrieval.topK) {
                        break;
                    }
                }

                String inputFingerprint = HashUtils.sha256Hex(
                        input.sampleId() + "|" + input.maskedContextRef() + "|" + input.goldTargetRef() + "|" + candidates.size()
                );

                RetrievalRecord out = new RetrievalRecord(
                        input.sampleId(),
                        stageConfigFingerprint,
                        inputFingerprint,
                        input.projectId(),
                        input.projectFingerprint(),
                        input.filePath(),
                        input.lineSpan(),
                        input.brokenLineRef(),
                        input.goldTargetRef(),
                        input.maskedContextRef(),
                        input.maskedContextRef(),
                        candidates,
                        List.copyOf(candidates),
                        leakDetected,
                        leakFiltered
                );
                writer.write(out);
            }
        }
    }
}
