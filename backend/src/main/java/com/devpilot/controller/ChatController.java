package com.devpilot.controller;

import com.devpilot.domain.ChatSession;
import com.devpilot.domain.RepoBranch;
import com.devpilot.domain.RepositoryEntity;
import com.devpilot.repository.ChatSessionRepository;
import com.devpilot.repository.RepoBranchRepository;
import com.devpilot.repository.RepositoryEntityRepository;
import com.devpilot.service.AiClientService;
import com.devpilot.service.CodeSearchService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/repos/{repoId}/chat")
@RequiredArgsConstructor
public class ChatController {

    private final RepositoryEntityRepository repositoryEntityRepository;
    private final RepoBranchRepository repoBranchRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final CodeSearchService codeSearchService;
    private final AiClientService aiClientService;
    private final ObjectMapper objectMapper;

    @GetMapping("/sessions")
    public List<ChatSession> listSessions(@PathVariable UUID repoId, Authentication authentication) {
        UUID userId = (UUID) authentication.getPrincipal();
        repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));
        return chatSessionRepository.findByUserIdAndRepositoryIdOrderByUpdatedAtDesc(userId, repoId);
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> streamChat(
            @PathVariable UUID repoId,
            @RequestBody Map<String, String> payload,
            Authentication authentication
    ) {
        UUID userId = (UUID) authentication.getPrincipal();
        RepositoryEntity repo = repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));

        String question = payload.getOrDefault("question", "").trim();
        String branchName = payload.getOrDefault("branch", repo.getDefaultBranch());

        RepoBranch branch = repoBranchRepository
                .findByRepositoryIdAndBranchName(repoId, branchName)
                .orElse(null);

        List<CodeSearchService.RetrievedChunk> retrieved = List.of();
        if (branch != null && aiClientService.isConfigured() && !question.isEmpty()) {
            try {
                float[] queryVec = aiClientService.createEmbedding(question);
                retrieved = codeSearchService.hybridSearch(repoId, branch.getId(), question, queryVec, 6);
            } catch (Exception ex) {
                log.warn("Embedding/search failed for repo {} branch {}: {}", repoId, branchName, ex.getMessage());
            }
        }

        List<Map<String, Object>> citationPayload = new ArrayList<>();
        StringBuilder contextBuilder = new StringBuilder();
        for (int i = 0; i < retrieved.size(); i++) {
            CodeSearchService.RetrievedChunk chunk = retrieved.get(i);
            int idx = i + 1;
            citationPayload.add(Map.of(
                    "index", idx,
                    "filePath", chunk.filePath(),
                    "startLine", chunk.startLine(),
                    "endLine", chunk.endLine(),
                    "commitSha", chunk.commitSha(),
                    "score", chunk.score()
            ));
            contextBuilder.append("[").append(idx).append("] ")
                    .append(chunk.filePath())
                    .append(" (L").append(chunk.startLine()).append("-").append(chunk.endLine()).append(")\n")
                    .append(chunk.content()).append("\n\n");
        }

        String citationsJson = toJson(citationPayload);
        String systemPrompt = """
                You are Devpilot, an expert AI software assistant.
                Answer the developer's question strictly based on the provided repository code context.
                Cite sources inline using [1], [2], etc. If the context is insufficient, say so clearly.
                """;
        String userPrompt = "Repository: " + repo.getFullName() + " (branch: " + branchName + ")\n\n"
                + (contextBuilder.isEmpty() ? "No indexed code chunks found yet.\n\n" : "Code Context:\n" + contextBuilder)
                + "Question: " + question;

        Flux<ServerSentEvent<String>> citationEvent = Flux.just(
                ServerSentEvent.<String>builder()
                        .event("citations")
                        .data(citationsJson)
                        .build()
        );

        Flux<ServerSentEvent<String>> tokenStream = aiClientService.streamChatCompletion(systemPrompt, userPrompt)
                .map(token -> ServerSentEvent.<String>builder()
                        .event("token")
                        .data(toJson(Map.of("token", token)))
                        .build())
                .onErrorResume(ex -> {
                    log.error("Chat streaming failed for repo {}", repoId, ex);
                    return Flux.just(ServerSentEvent.<String>builder()
                            .event("token")
                            .data(toJson(Map.of("token", "\n\n**Error:** " + ex.getMessage())))
                            .build());
                });

        Flux<ServerSentEvent<String>> doneEvent = Flux.just(
                ServerSentEvent.<String>builder()
                        .event("done")
                        .data("[DONE]")
                        .build()
        );

        return citationEvent.concatWith(tokenStream).concatWith(doneEvent);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "[]";
        }
    }
}
