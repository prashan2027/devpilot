package com.devpilot.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
public class GitHubClientService {

    private final WebClient webClient;

    public GitHubClientService(WebClient.Builder builder) {
        this.webClient = builder
                .baseUrl("https://api.github.com")
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .codecs(c -> c.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();
    }

    public List<Map<String, Object>> listUserRepositories(String accessToken) {
        return webClient.get()
                .uri("/user/repos?sort=updated&per_page=50&affiliation=owner,collaborator")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
                .block();
    }

    public List<Map<String, Object>> listBranches(String accessToken, String owner, String repo) {
        return webClient.get()
                .uri("/repos/{owner}/{repo}/branches?per_page=50", owner, repo)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
                .block();
    }

    public JsonNode getBranch(String accessToken, String owner, String repo, String branch) {
        return webClient.get()
                .uri("/repos/{owner}/{repo}/branches/{branch}", owner, repo, branch)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .block();
    }

    public JsonNode getRecursiveTree(String accessToken, String owner, String repo, String sha) {
        return webClient.get()
                .uri("/repos/{owner}/{repo}/git/trees/{sha}?recursive=1", owner, repo, sha)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .block();
    }

    public String getBlobContent(String accessToken, String owner, String repo, String blobSha) {
        JsonNode node = webClient.get()
                .uri("/repos/{owner}/{repo}/git/blobs/{sha}", owner, repo, blobSha)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .block();

        if (node == null || !node.has("content")) {
            return "";
        }
        String encoded = node.get("content").asText();
        return new String(Base64.getMimeDecoder().decode(encoded));
    }

    public List<Map<String, Object>> listPullRequests(String accessToken, String owner, String repo) {
        return webClient.get()
                .uri("/repos/{owner}/{repo}/pulls?state=open&per_page=30", owner, repo)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
                .block();
    }

    public String getPullRequestDiff(String accessToken, String owner, String repo, int prNumber) {
        return webClient.get()
                .uri("/repos/{owner}/{repo}/pulls/{prNumber}", owner, repo, prNumber)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header(HttpHeaders.ACCEPT, "application/vnd.github.v3.diff")
                .accept(MediaType.TEXT_PLAIN)
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }
}
