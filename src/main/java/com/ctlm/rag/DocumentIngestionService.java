package com.ctlm.rag;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RAG ingestion: load the knowledge-base markdown files, chunk them, and write the chunks to the vector store.
 * The vector store embeds each chunk with the configured embedding model.
 *
 * Runs at startup. It is safe to run repeatedly: for each source file the old chunks are deleted first and
 * the new chunks get deterministic ids. If no {@link VectorStore} bean is configured (RAG infrastructure not
 * set up yet) or ingestion fails, the application still starts normally.
 */
@Slf4j
@Service
public class DocumentIngestionService implements ApplicationRunner {

    public record IngestionResult(int files, int chunks, List<String> failed) {
    }

    private final ObjectProvider<VectorStore> vectorStoreProvider;
    private final ResourcePatternResolver resolver;
    private final String docsPattern;
    private final boolean enabled;
    private final TokenTextSplitter splitter = new TokenTextSplitter();

    public DocumentIngestionService(ObjectProvider<VectorStore> vectorStoreProvider,
                                    ResourcePatternResolver resolver,
                                    @Value("${rag.docs-pattern:classpath:docs/*.md}") String docsPattern,
                                    @Value("${rag.ingestion.enabled:true}") boolean enabled) {
        this.vectorStoreProvider = vectorStoreProvider;
        this.resolver = resolver;
        this.docsPattern = docsPattern;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.info("[RAG] ingestion disabled (rag.ingestion.enabled=false)");
            return;
        }
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
        if (vectorStore == null) {
            log.info("[RAG] no VectorStore configured - skipping document ingestion");
            return;
        }
        try {
            IngestionResult result = ingestAll(vectorStore);
            log.info("[RAG] ingestion done: {} files, {} chunks, {} failed {}",
                    result.files(), result.chunks(), result.failed().size(), result.failed());
        } catch (Exception e) {
            // Never block application startup (for example when the embedding service is down).
            log.warn("[RAG] ingestion failed, the assistant will run without documentation: {}", e.toString(), e);
        }
    }

    public IngestionResult ingestAll(VectorStore vectorStore) throws IOException {
        Resource[] resources = resolver.getResources(docsPattern);
        int files = 0;
        int chunks = 0;
        List<String> failed = new ArrayList<>();

        for (Resource resource : resources) {
            String source = resource.getFilename();
            try {
                String raw = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                DocParser.ParsedDoc parsed = DocParser.parse(source, raw);
                chunks += ingestOne(vectorStore, parsed);
                files++;
            } catch (Exception e) {
                failed.add(source);
                // toString() (not getMessage()) so the exception type is visible even when the message is null.
                log.warn("[RAG] skipped {}: {}", source, e.toString());
            }
        }
        return new IngestionResult(files, chunks, failed);
    }

    private int ingestOne(VectorStore vectorStore, DocParser.ParsedDoc parsed) {
        List<Document> split = splitter.apply(List.of(new Document(parsed.body(), parsed.metadata())));

        List<Document> chunks = new ArrayList<>(split.size());
        for (int i = 0; i < split.size(); i++) {
            Document chunk = split.get(i);
            Map<String, Object> metadata = new HashMap<>(chunk.getMetadata());
            metadata.put("chunkIndex", i);
            chunks.add(Document.builder()
                    .id(chunkId(parsed.source(), i, chunk.getText()))
                    .text(chunk.getText())
                    .metadata(metadata)
                    .build());
        }

        // Remove the previous version of this file first, so edited or shortened files leave no stale chunks.
        vectorStore.delete("source == '" + parsed.source() + "'");
        vectorStore.add(chunks);
        log.info("[RAG] ingested {} -> {} chunk(s) (cnfType={}, docType={})",
                parsed.source(), chunks.size(), parsed.metadata().get("cnfType"), parsed.metadata().get("docType"));
        return chunks.size();
    }

    /** Same file + position + text always gives the same id, so re-ingesting overwrites instead of duplicating. */
    static String chunkId(String source, int index, String text) {
        return UUID.nameUUIDFromBytes((source + "#" + index + "#" + text).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
