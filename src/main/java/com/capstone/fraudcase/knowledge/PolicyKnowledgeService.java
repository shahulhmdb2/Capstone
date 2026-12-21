package com.capstone.fraudcase.knowledge;

import com.capstone.fraudcase.config.CapstoneProperties;
import com.capstone.fraudcase.tools.ToolResults.PolicyChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ingests approved synthetic policy markdown, splits it into section-level
 * chunks with provenance metadata, embeds it into the configured
 * {@link VectorStore} and serves similarity search with Top-K + threshold.
 */
@Service
public class PolicyKnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(PolicyKnowledgeService.class);

    private final VectorStore vectorStore;
    private final CapstoneProperties properties;
    private final ResourcePatternResolver resourceResolver;

    private volatile int ingestedChunks = 0;

    public PolicyKnowledgeService(VectorStore vectorStore, CapstoneProperties properties,
                                  ResourcePatternResolver resourceResolver) {
        this.vectorStore = vectorStore;
        this.properties = properties;
        this.resourceResolver = resourceResolver;
    }

    /** (Re)ingests every markdown document under the configured location. */
    public synchronized Map<String, Object> ingestAll() {
        List<Document> chunks = new ArrayList<>();
        List<String> files = new ArrayList<>();
        try {
            Resource[] resources = resourceResolver.getResources(
                    properties.getRetrieval().getKnowledgeLocation() + "/*.md");
            for (Resource resource : resources) {
                files.add(resource.getFilename());
                chunks.addAll(chunk(resource));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read knowledge pack", e);
        }
        vectorStore.add(chunks);
        ingestedChunks = chunks.size();
        log.info("Ingested {} chunks from {} policy documents", chunks.size(), files.size());
        return Map.of("files", files, "chunks", chunks.size());
    }

    /** Top-K similarity search constrained by the configured threshold. */
    public List<PolicyChunk> search(String query) {
        return search(query, properties.getRetrieval().getTopK());
    }

    public List<PolicyChunk> search(String query, int topK) {
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(properties.getRetrieval().getSimilarityThreshold())
                .build();
        return vectorStore.similaritySearch(request).stream()
                .map(this::toChunk)
                .toList();
    }

    public int ingestedChunks() { return ingestedChunks; }

    private PolicyChunk toChunk(Document doc) {
        Map<String, Object> meta = doc.getMetadata();
        Double score = doc.getScore() != null ? doc.getScore()
                : meta.get("distance") instanceof Number n ? 1.0 - n.doubleValue() : null;
        return new PolicyChunk(
                str(meta.get("source")),
                str(meta.get("section")),
                str(meta.get("chunkId")),
                score,
                doc.getText());
    }

    /** Splits a markdown policy on headings; each chunk keeps document metadata. */
    List<Document> chunk(Resource resource) throws IOException {
        String text = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String[] lines = text.split("\\R");

        Map<String, String> header = new LinkedHashMap<>();
        List<String[]> sections = new ArrayList<>();   // [heading, body]
        StringBuilder current = new StringBuilder();
        String currentHeading = "header";
        boolean inHeader = true;

        for (String line : lines) {
            if (inHeader && line.matches("^[a-zA-Z]+:.*")) {
                int idx = line.indexOf(':');
                header.put(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
                continue;
            }
            if (line.startsWith("##")) {
                if (currentHeading != null || !current.isEmpty()) {
                    flush(sections, currentHeading, current);
                }
                inHeader = false;
                currentHeading = line.replaceFirst("^#+\\s*", "").trim();
                current = new StringBuilder();
            } else {
                if (!line.isBlank()) inHeader = false;
                current.append(line).append('\n');
            }
        }
        flush(sections, currentHeading, current);

        String docId = header.getOrDefault("documentId", resource.getFilename());
        List<Document> docs = new ArrayList<>();
        int seq = 0;
        for (String[] section : sections) {
            String body = section[1].trim();
            if (body.isEmpty() && "header".equals(section[0])) continue;
            String chunkId = docId.toLowerCase().replaceAll("[^a-z0-9]+", "-")
                    .replaceAll("^-|-$", "") + "-" + String.format("%03d", ++seq);
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("source", resource.getFilename());
            meta.put("section", section[0]);
            meta.put("chunkId", chunkId);
            meta.put("documentId", docId);
            meta.put("version", header.getOrDefault("version", "unknown"));
            meta.put("owner", header.getOrDefault("owner", "unknown"));
            meta.put("status", header.getOrDefault("status", "TRAINING_ONLY"));
            docs.add(new Document(chunkId, section[0] + "\n" + body, meta));
        }
        return docs;
    }

    private static void flush(List<String[]> sections, String heading, StringBuilder body) {
        if (heading != null && !body.toString().isBlank()) {
            sections.add(new String[]{heading, body.toString()});
        }
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }
}
