package com.devpilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class CodeChunkingService {

    private static final int LINES_PER_CHUNK = 80;
    private static final int OVERLAP_LINES = 15;
    private static final int MAX_FILE_BYTES = 200_000;

    private static final Set<String> IGNORED_PREFIXES = Set.of(
            "node_modules/", "target/", "dist/", "build/", ".git/", ".idea/", ".vscode/", "vendor/"
    );

    private static final Set<String> IGNORED_EXTENSIONS = Set.of(
            ".png", ".jpg", ".jpeg", ".gif", ".ico", ".svg", ".webp",
            ".pdf", ".zip", ".jar", ".war", ".class", ".exe", ".dll", ".so",
            ".lock", ".woff", ".woff2", ".ttf", ".eot", ".mp4", ".mp3"
    );

    private static final Set<String> IGNORED_FILENAMES = Set.of(
            "package-lock.json", "yarn.lock", "pnpm-lock.yaml", "poetry.lock", "cargo.lock"
    );

    public record CodeChunkSlice(
            int chunkIndex,
            int startLine,
            int endLine,
            String language,
            String content,
            int tokenEstimate
    ) {}

    public boolean shouldIgnore(String filePath, int byteSize) {
        if (byteSize <= 0 || byteSize > MAX_FILE_BYTES) {
            return true;
        }
        String lower = filePath.toLowerCase();
        for (String prefix : IGNORED_PREFIXES) {
            if (lower.startsWith(prefix) || lower.contains("/" + prefix)) {
                return true;
            }
        }
        String fileName = lower.contains("/") ? lower.substring(lower.lastIndexOf('/') + 1) : lower;
        if (IGNORED_FILENAMES.contains(fileName)) {
            return true;
        }
        for (String ext : IGNORED_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    public String detectLanguage(String filePath) {
        String lower = filePath.toLowerCase();
        if (lower.endsWith(".java")) return "java";
        if (lower.endsWith(".js") || lower.endsWith(".jsx")) return "javascript";
        if (lower.endsWith(".ts") || lower.endsWith(".tsx")) return "typescript";
        if (lower.endsWith(".py")) return "python";
        if (lower.endsWith(".sql")) return "sql";
        if (lower.endsWith(".yml") || lower.endsWith(".yaml")) return "yaml";
        if (lower.endsWith(".json")) return "json";
        if (lower.endsWith(".md")) return "markdown";
        if (lower.endsWith(".xml")) return "xml";
        if (lower.endsWith(".go")) return "go";
        return "text";
    }

    public List<CodeChunkSlice> chunkFile(String filePath, String content) {
        List<CodeChunkSlice> slices = new ArrayList<>();
        if (content == null || content.isBlank()) {
            return slices;
        }

        String[] lines = content.split("\r?\n", -1);
        String language = detectLanguage(filePath);
        int step = LINES_PER_CHUNK - OVERLAP_LINES;
        int chunkIndex = 0;

        for (int start = 0; start < lines.length; start += step) {
            int end = Math.min(start + LINES_PER_CHUNK, lines.length);
            StringBuilder sb = new StringBuilder();
            for (int i = start; i < end; i++) {
                sb.append(lines[i]).append('\n');
            }
            String chunkText = sb.toString().trim();
            if (!chunkText.isEmpty()) {
                int tokenEstimate = Math.max(1, chunkText.length() / 4);
                slices.add(new CodeChunkSlice(
                        chunkIndex++,
                        start + 1,
                        end,
                        language,
                        chunkText,
                        tokenEstimate
                ));
            }
            if (end == lines.length) {
                break;
            }
        }

        return slices;
    }
}
