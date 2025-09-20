package com.innovation.releasebot.controller;

import com.innovation.releasebot.model.BitbucketWebhookPayload;
import com.innovation.releasebot.service.ReleaseTrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/webhook")
@RequiredArgsConstructor
@Slf4j
public class WebhookController {

    private final ReleaseTrackingService releaseTrackingService;

    @PostMapping("/bitbucket")
    public ResponseEntity<?> handleBitbucketWebhook(
            @RequestBody BitbucketWebhookPayload payload,
            @RequestHeader(value = "X-Event-Key", required = false) String eventKey) {

        log.info("Received Bitbucket webhook: eventKey={}, prId={}",
                eventKey, payload.getPullRequest() != null ? payload.getPullRequest().getId() : "N/A");

        try {
            // Only process PR merged events
            if ("pr:merged".equals(eventKey) && payload.getPullRequest() != null) {
                log.info("Processing PR merge: {} -> {}",
                        payload.getPullRequest().getTitle(),
                        payload.getRepository().getName());

                // Process asynchronously to return quickly to Bitbucket
                releaseTrackingService.processReleaseAsync(payload);

                return ResponseEntity.ok()
                        .body(Map.of(
                                "status", "accepted",
                                "message", "PR merge processing started",
                                "prId", payload.getPullRequest().getId()
                        ));
            } else {
                log.debug("Ignoring webhook event: {}", eventKey);
                return ResponseEntity.ok()
                        .body(Map.of("status", "ignored", "eventKey", eventKey));
            }
        } catch (Exception e) {
            log.error("Error processing Bitbucket webhook", e);
            return ResponseEntity.internalServerError()
                    .body(Map.of(
                            "status", "error",
                            "message", e.getMessage()
                    ));
        }
    }

    @GetMapping("/health")
    public ResponseEntity<?> healthCheck() {
        return ResponseEntity.ok()
                .body(Map.of(
                        "status", "healthy",
                        "timestamp", java.time.Instant.now(),
                        "service", "ReleaseBot Webhook Handler"
                ));
    }
}