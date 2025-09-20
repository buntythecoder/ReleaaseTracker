package com.innovation.releasebot.service;

import com.innovation.releasebot.model.BitbucketWebhookPayload;
import com.innovation.releasebot.model.ReleaseAnalysis;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReleaseTrackingService {

    private final AIAnalysisService aiAnalysisService;
    private final ConfluenceService confluenceService;
    private final BitbucketService bitbucketService;
    private final ReleaseClassificationService releaseClassificationService;

    @Async
    public void processReleaseAsync(BitbucketWebhookPayload payload) {
        try {
            processRelease(payload);
        } catch (Exception e) {
            log.error("Error processing release asynchronously", e);
        }
    }

    public void processRelease(BitbucketWebhookPayload payload) {
        log.info("Starting release processing for PR: {}", payload.getPullRequest().getId());

        // 1. Classify the release type and branch
        ReleaseAnalysis.ReleaseContext releaseContext = releaseClassificationService
                .classifyRelease(payload);

        log.info("Release classification: type={}, branch={}, impact={}",
                releaseContext.getReleaseType(),
                releaseContext.getTargetBranch(),
                releaseContext.getImpactLevel());

        // 2. Get file changes from Bitbucket
        String diffContent = bitbucketService.getPullRequestDiff(
                payload.getRepository().getProject().getKey(),
                payload.getRepository().getSlug(),
                payload.getPullRequest().getId()
        );

        // 3. Analyze with AI (Copilot/OpenAI)
        ReleaseAnalysis analysis = aiAnalysisService.analyzeRelease(payload, diffContent, releaseContext);

        log.info("AI analysis completed: storyId={}, riskScore={}, confidence={}",
                analysis.getStoryExtraction().getStoryId(),
                analysis.getRiskAssessment().getOverallRisk(),
                analysis.getConfidence());

        // 4. Create Confluence page with release tracking
        String confluencePageUrl = confluenceService.createReleaseTrackingPage(payload, analysis, releaseContext);

        log.info("Release tracking completed. Confluence page: {}", confluencePageUrl);

        // 5. Send notifications (optional - implement if needed)
        // notificationService.sendReleaseNotification(payload, analysis, confluencePageUrl);
    }
}