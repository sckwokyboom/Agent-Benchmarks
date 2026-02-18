package dev.codefixes.bench.retrieval;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import dev.codefixes.bench.core.pipeline.StageContext;
import dev.codefixes.bench.core.plugin.spi.IndexBuilder;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.store.FSDirectory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class LuceneProjectIndexer implements IndexBuilder {
    private final JavaParser parser = new JavaParser();

    @Override
    public String id() {
        return "lucene-bm25";
    }

    @Override
    public Path buildIndex(StageContext context, String indexId) throws Exception {
        Path indexDir = context.runDir().resolve("indices").resolve(indexId);
        Files.createDirectories(indexDir);

        try (FSDirectory directory = FSDirectory.open(indexDir);
             IndexWriter writer = new IndexWriter(directory, new IndexWriterConfig(new StandardAnalyzer()))) {
            AtomicInteger counter = new AtomicInteger();

            List<Path> files;
            try (var stream = Files.walk(context.projectPath())) {
                files = stream
                        .filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".java"))
                        .toList();
            }

            for (Path file : files) {
                String relPath = context.projectPath().relativize(file).toString().replace('\\', '/');
                String text = Files.readString(file, StandardCharsets.UTF_8);
                ParseResult<CompilationUnit> result = parser.parse(text);
                if (result.getResult().isEmpty()) {
                    addChunkDocs(context, writer, relPath, text, counter, context.runConfig().retrieval.chunkLines);
                    continue;
                }
                CompilationUnit cu = result.getResult().get();
                List<MethodDeclaration> methods = cu.findAll(MethodDeclaration.class);
                if (methods.isEmpty()) {
                    addChunkDocs(context, writer, relPath, text, counter, context.runConfig().retrieval.chunkLines);
                    continue;
                }

                for (MethodDeclaration method : methods) {
                    String methodText = method.toString();
                    int start = method.getRange().map(r -> r.begin.line).orElse(1);
                    int end = method.getRange().map(r -> r.end.line).orElse(start);
                    String docId = "doc-" + counter.incrementAndGet();
                    var textRef = context.blobGateway().put(methodText.getBytes(StandardCharsets.UTF_8));

                    Document doc = new Document();
                    doc.add(new StringField("doc_id", docId, Field.Store.YES));
                    doc.add(new StringField("doc_type", "method", Field.Store.YES));
                    doc.add(new StringField("file_path", relPath, Field.Store.YES));
                    doc.add(new StoredField("start_line", start));
                    doc.add(new StoredField("end_line", end));
                    doc.add(new StringField("text_ref", textRef.toString(), Field.Store.YES));
                    doc.add(new TextField("text", methodText, Field.Store.NO));
                    writer.addDocument(doc);
                }
            }

            writer.commit();
        }

        return indexDir;
    }

    private void addChunkDocs(StageContext context,
                              IndexWriter writer,
                              String relPath,
                              String fileText,
                              AtomicInteger counter,
                              int chunkLines) throws Exception {
        String[] lines = fileText.split("\\R", -1);
        for (int i = 0; i < lines.length; i += chunkLines) {
            int end = Math.min(lines.length, i + chunkLines);
            String chunk = String.join("\n", java.util.Arrays.asList(lines).subList(i, end));
            String docId = "chunk-" + counter.incrementAndGet() + "-" + UUID.randomUUID();
            var textRef = context.blobGateway().put(chunk.getBytes(StandardCharsets.UTF_8));

            Document doc = new Document();
            doc.add(new StringField("doc_id", docId, Field.Store.YES));
            doc.add(new StringField("doc_type", "chunk", Field.Store.YES));
            doc.add(new StringField("file_path", relPath, Field.Store.YES));
            doc.add(new StoredField("start_line", i + 1));
            doc.add(new StoredField("end_line", end));
            doc.add(new StringField("text_ref", textRef.toString(), Field.Store.YES));
            doc.add(new TextField("text", chunk, Field.Store.NO));
            writer.addDocument(doc);
        }
    }
}
