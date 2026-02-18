package dev.codefixes.bench.dataset;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import dev.codefixes.bench.core.config.RunConfig;
import dev.codefixes.bench.core.model.BlobRef;
import dev.codefixes.bench.core.model.BreakType;
import dev.codefixes.bench.core.model.LineSpan;
import dev.codefixes.bench.core.model.SampleRecord;
import dev.codefixes.bench.core.pipeline.StageContext;
import dev.codefixes.bench.core.util.CanonicalJson;
import dev.codefixes.bench.core.util.HashUtils;
import dev.codefixes.bench.io.artifact.ArtifactWriter;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

public class DatasetGenerator {
    private final JavaParser parser = new JavaParser();

    public long generate(StageContext context, String stageConfigFingerprint, ArtifactWriter<SampleRecord> writer) throws Exception {
        RunConfig.DatasetConfig dataset = context.runConfig().dataset;
        RunConfig.DatasetFilters filters = dataset.filters;

        List<Path> files;
        try (var stream = Files.walk(context.projectPath())) {
            files = stream
                    .filter(Files::isRegularFile)
                    .filter(path -> hasAllowedExtension(path, filters.fileExtensions))
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
        }

        long count = 0;
        for (Path file : files) {
            if (count >= filters.sampleLimit) {
                break;
            }
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            ParseResult<CompilationUnit> result = parser.parse(file);
            if (result.getResult().isEmpty()) {
                continue;
            }
            CompilationUnit cu = result.getResult().get();

            for (MethodCallExpr call : cu.findAll(MethodCallExpr.class)) {
                if (count >= filters.sampleLimit) {
                    break;
                }
                if (call.getArguments().size() < 2 || call.getRange().isEmpty()) {
                    continue;
                }

                int start = call.getRange().get().begin.line;
                int end = call.getRange().get().end.line;
                if (start <= 0 || end > lines.size()) {
                    continue;
                }

                String originalLine = String.join("\n", lines.subList(start - 1, end));
                if (originalLine.length() < filters.minLineLength || originalLine.length() > filters.maxLineLength) {
                    continue;
                }

                long seed = Long.parseUnsignedLong(HashUtils.sha256Hex(file.toString() + ":" + start).substring(0, 16), 16);
                Random random = new Random(seed);
                BreakType breakType = chooseBreakType(dataset.breakTypeProbabilities, random);
                BreakResult breakResult = applyBreak(call, breakType, dataset.addArgExpressions, random);
                if (breakResult == null) {
                    continue;
                }

                String brokenLine = originalLine.replaceFirst(
                        java.util.regex.Pattern.quote(call.toString()),
                        java.util.regex.Matcher.quoteReplacement(breakResult.brokenCallText)
                );
                if (Objects.equals(originalLine, brokenLine)) {
                    continue;
                }

                if (dataset.quickParseValidation && !quickValidateLine(brokenLine)) {
                    continue;
                }

                int window = dataset.contextWindowLines;
                int from = Math.max(1, start - window);
                int to = Math.min(lines.size(), end + window);

                String prefix = from <= start - 1 ? String.join("\n", lines.subList(from - 1, start - 1)) : "";
                String suffix = end + 1 <= to ? String.join("\n", lines.subList(end, to)) : "";
                String contextWindow = String.join("\n", lines.subList(from - 1, to));
                if (contextWindow.length() > filters.maxContextChars) {
                    continue;
                }

                BlobRef originalRef = context.blobGateway().put(originalLine.getBytes(StandardCharsets.UTF_8));
                BlobRef brokenRef = context.blobGateway().put(brokenLine.getBytes(StandardCharsets.UTF_8));
                BlobRef prefixRef = context.blobGateway().put(prefix.getBytes(StandardCharsets.UTF_8));
                BlobRef suffixRef = context.blobGateway().put(suffix.getBytes(StandardCharsets.UTF_8));
                BlobRef windowRef = context.blobGateway().put(contextWindow.getBytes(StandardCharsets.UTF_8));

                String relPath = context.projectPath().relativize(file).toString().replace('\\', '/');
                LineSpan lineSpan = new LineSpan(start, end);
                String breakParamsJson = CanonicalJson.canonicalString(breakResult.params);
                String sampleId = HashUtils.sha256Hex(
                        context.projectFingerprint().contentHash()
                                + "|" + relPath
                                + "|" + lineSpan.startLine() + ":" + lineSpan.endLine()
                                + "|" + breakType
                                + "|" + breakParamsJson
                                + "|" + originalRef
                );
                String inputFingerprint = HashUtils.sha256Hex(relPath + "|" + lineSpan.startLine() + "|" + originalRef);

                SampleRecord record = new SampleRecord(
                        sampleId,
                        stageConfigFingerprint,
                        inputFingerprint,
                        dataset.projectId,
                        context.projectFingerprint(),
                        relPath,
                        lineSpan,
                        originalRef,
                        brokenRef,
                        prefixRef,
                        suffixRef,
                        windowRef,
                        breakType,
                        breakResult.params
                );
                writer.write(record);
                count++;
            }
        }

        return count;
    }

    private static boolean hasAllowedExtension(Path path, List<String> extensions) {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        for (String ext : extensions) {
            if (lower.endsWith(ext.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static BreakType chooseBreakType(Map<BreakType, Double> probabilities, Random random) {
        if (probabilities == null || probabilities.isEmpty()) {
            return BreakType.SWAP_ARGS;
        }
        double total = probabilities.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total <= 0.0) {
            return BreakType.SWAP_ARGS;
        }
        double v = random.nextDouble() * total;
        double acc = 0;
        for (Map.Entry<BreakType, Double> entry : probabilities.entrySet()) {
            acc += entry.getValue();
            if (v <= acc) {
                return entry.getKey();
            }
        }
        return BreakType.SWAP_ARGS;
    }

    private static BreakResult applyBreak(MethodCallExpr sourceCall,
                                          BreakType breakType,
                                          List<String> addArgExpressions,
                                          Random random) {
        MethodCallExpr call = sourceCall.clone();
        NodeList<Expression> args = new NodeList<>();
        args.addAll(call.getArguments());

        Map<String, Object> params = new LinkedHashMap<>();
        switch (breakType) {
            case SWAP_ARGS -> {
                if (args.size() < 2) {
                    return null;
                }
                int i = random.nextInt(args.size());
                int j = random.nextInt(args.size() - 1);
                if (j >= i) {
                    j++;
                }
                Expression a = args.get(i);
                Expression b = args.get(j);
                args.set(i, b);
                args.set(j, a);
                params.put("i", i);
                params.put("j", j);
            }
            case DROP_ARG -> {
                if (args.isEmpty()) {
                    return null;
                }
                int i = random.nextInt(args.size());
                Expression removed = args.remove(i);
                params.put("i", i);
                params.put("removed", removed.toString());
                if (args.isEmpty()) {
                    return null;
                }
            }
            case ADD_ARG -> {
                if (addArgExpressions == null || addArgExpressions.isEmpty()) {
                    return null;
                }
                String expression = addArgExpressions.get(random.nextInt(addArgExpressions.size()));
                try {
                    args.add(StaticJavaParser.parseExpression(expression));
                } catch (Exception e) {
                    return null;
                }
                params.put("expr", expression);
                params.put("index", args.size() - 1);
            }
            default -> throw new IllegalStateException("Unexpected value: " + breakType);
        }

        call.setArguments(args);
        return new BreakResult(call.toString(), params);
    }

    private static boolean quickValidateLine(String line) {
        String statement = line.trim();
        if (!statement.endsWith(";")) {
            statement = statement + ";";
        }
        String snippet = "class __Tmp { void __m() { " + statement + " } }";
        try {
            StaticJavaParser.parse(snippet);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private record BreakResult(String brokenCallText, Map<String, Object> params) {
    }
}
