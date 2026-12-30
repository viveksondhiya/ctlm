package com.ctlm.rag;

import com.ctlm.statemachine.LcmState;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Parses a knowledge-base markdown file.
 *
 * <pre>
 * cnfType: CU-UP            (required)
 * docType: runbook          (required)
 * state: INSTANTIATION_...  (optional, must be an LcmState name)
 * ---
 * # Title
 * body...
 * </pre>
 *
 * The header lines become chunk metadata, which the retrieval step uses for filtering and citations.
 */
public final class DocParser {

    public static final Set<String> CNF_TYPES = Set.of("CU-CP", "CU-UP", "DU", "NS", "ALL");
    public static final Set<String> DOC_TYPES = Set.of("runbook", "state-guide", "architecture", "api", "incident");

    /** Only safe file names are accepted, because the name is used inside a vector-store filter expression. */
    private static final Pattern SAFE_SOURCE = Pattern.compile("[A-Za-z0-9._-]+");

    private DocParser() {
    }

    public record ParsedDoc(String source, Map<String, Object> metadata, String body) {
    }

    public static ParsedDoc parse(String source, String raw) {
        if (source == null || !SAFE_SOURCE.matcher(source).matches()) {
            throw new IllegalArgumentException("Unsafe or missing source file name: " + source);
        }
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(source + ": file is empty");
        }

        String[] lines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n", -1);

        int separator = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().equals("---")) {
                separator = i;
                break;
            }
        }
        if (separator < 0) {
            throw new IllegalArgumentException(source + ": missing '---' line after the header");
        }

        Map<String, String> header = new LinkedHashMap<>();
        for (int i = 0; i < separator; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                throw new IllegalArgumentException(source + ": bad header line '" + line + "' (expected key: value)");
            }
            header.put(line.substring(0, colon).trim(), line.substring(colon + 1).trim());
        }

        String cnfType = require(source, header, "cnfType");
        String docType = require(source, header, "docType");
        if (!CNF_TYPES.contains(cnfType)) {
            throw new IllegalArgumentException(source + ": invalid cnfType '" + cnfType + "', allowed " + CNF_TYPES);
        }
        if (!DOC_TYPES.contains(docType)) {
            throw new IllegalArgumentException(source + ": invalid docType '" + docType + "', allowed " + DOC_TYPES);
        }
        String state = header.get("state");
        if (state != null) {
            try {
                LcmState.valueOf(state);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(source + ": invalid state '" + state + "', not an LcmState");
            }
        }

        StringBuilder body = new StringBuilder();
        for (int i = separator + 1; i < lines.length; i++) {
            body.append(lines[i]).append('\n');
        }
        String text = body.toString().trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException(source + ": body is empty");
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", source);
        metadata.put("cnfType", cnfType);
        metadata.put("docType", docType);
        if (state != null) {
            metadata.put("state", state);
        }
        for (String line : text.split("\n")) {
            if (line.startsWith("# ")) {
                metadata.put("title", line.substring(2).trim());
                break;
            }
        }
        return new ParsedDoc(source, metadata, text);
    }

    private static String require(String source, Map<String, String> header, String key) {
        String value = header.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(source + ": missing required header '" + key + "'");
        }
        return value;
    }
}
