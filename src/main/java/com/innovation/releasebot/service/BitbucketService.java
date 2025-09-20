package com.innovation.releasebot.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class BitbucketService {

    private final RestTemplate restTemplate;

    @Value("${bitbucket.base-url}")
    private String bitbucketBaseUrl;

    @Value("${bitbucket.username}")
    private String username;

    @Value("${bitbucket.password}")
    private String password;

    public String getPullRequestDiff(String projectKey, String repositorySlug, Long pullRequestId) {
        try {
            String url = String.format("%s/rest/api/1.0/projects/%s/repos/%s/pull-requests/%d/diff",
                    bitbucketBaseUrl, projectKey, repositorySlug, pullRequestId);

            HttpHeaders headers = createAuthHeaders();
            headers.set("Accept", "text/plain");

            HttpEntity<String> entity = new HttpEntity<>(headers);

            log.info("Fetching PR diff from: {}", url);
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                return response.getBody();
            } else {
                log.warn("Failed to fetch diff, status: {}", response.getStatusCode());
                return null;
            }
        } catch (Exception e) {
            log.error("Error fetching PR diff for PR: {}", pullRequestId, e);
            return null;
        }
    }

    public String getPullRequestFiles(String projectKey, String repositorySlug, Long pullRequestId) {
        try {
            String url = String.format("%s/rest/api/1.0/projects/%s/repos/%s/pull-requests/%d/changes",
                    bitbucketBaseUrl, projectKey, repositorySlug, pullRequestId);

            HttpHeaders headers = createAuthHeaders();
            HttpEntity<String> entity = new HttpEntity<>(headers);

            log.info("Fetching PR file changes from: {}", url);
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                return response.getBody();
            } else {
                log.warn("Failed to fetch file changes, status: {}", response.getStatusCode());
                return null;
            }
        } catch (Exception e) {
            log.error("Error fetching PR file changes for PR: {}", pullRequestId, e);
            return null;
        }
    }

    private HttpHeaders createAuthHeaders() {
        HttpHeaders headers = new HttpHeaders();
        String auth = username + ":" + password;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
        headers.set("Authorization", "Basic " + encodedAuth);
        headers.set("Content-Type", "application/json");
        return headers;
    }
}