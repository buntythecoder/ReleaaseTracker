package com.innovation.releasebot.service;

import com.innovation.releasebot.model.BitbucketWebhookPayload;
import com.innovation.releasebot.model.ReleaseAnalysis;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Service
@Slf4j
public class ReleaseClassificationService {

    private static final Pattern RELEASE_BRANCH_PATTERN = Pattern.compile("^(release|hotfix)/.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern FEATURE_BRANCH_PATTERN = Pattern.compile("^(feature|feat)/.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern BUGFIX_BRANCH_PATTERN = Pattern.compile("^(bugfix|fix)/.*", Pattern.CASE_INSENSITIVE);

    public ReleaseAnalysis.ReleaseContext classifyRelease(BitbucketWebhookPayload payload) {
        String fromBranch = payload.getPullRequest().getFromRef().getDisplayId();
        String toBranch = payload.getPullRequest().getToRef().getDisplayId();
        String prTitle = payload.getPullRequest().getTitle();
        String prDescription = payload.getPullRequest().getDescription();

        ReleaseAnalysis.ReleaseContext context = new ReleaseAnalysis.ReleaseContext();
        context.setSourceBranch(fromBranch);
        context.setTargetBranch(toBranch);

        // Determine release type based on target branch and source branch patterns
        if ("main".equals(toBranch) || "master".equals(toBranch)) {
            if (RELEASE_BRANCH_PATTERN.matcher(fromBranch).matches()) {
                context.setReleaseType(ReleaseAnalysis.ReleaseType.PRODUCTION_RELEASE);
                context.setImpactLevel(ReleaseAnalysis.ImpactLevel.HIGH);
                context.setPriority(ReleaseAnalysis.Priority.HIGH);
            } else if (fromBranch.toLowerCase().contains("hotfix")) {
                context.setReleaseType(ReleaseAnalysis.ReleaseType.HOTFIX);
                context.setImpactLevel(ReleaseAnalysis.ImpactLevel.CRITICAL);
                context.setPriority(ReleaseAnalysis.Priority.CRITICAL);
            } else {
                context.setReleaseType(ReleaseAnalysis.ReleaseType.DIRECT_TO_MAIN);
                context.setImpactLevel(ReleaseAnalysis.ImpactLevel.MEDIUM);
                context.setPriority(ReleaseAnalysis.Priority.MEDIUM);
            }
        } else if ("develop".equals(toBranch) || "development".equals(toBranch)) {
            context.setReleaseType(ReleaseAnalysis.ReleaseType.DEVELOPMENT_MERGE);
            context.setImpactLevel(ReleaseAnalysis.ImpactLevel.LOW);
            context.setPriority(ReleaseAnalysis.Priority.LOW);
        } else if (toBranch.toLowerCase().contains("release")) {
            context.setReleaseType(ReleaseAnalysis.ReleaseType.RELEASE_PREPARATION);
            context.setImpactLevel(ReleaseAnalysis.ImpactLevel.HIGH);
            context.setPriority(ReleaseAnalysis.Priority.HIGH);
        } else {
            context.setReleaseType(ReleaseAnalysis.ReleaseType.FEATURE_MERGE);
            context.setImpactLevel(ReleaseAnalysis.ImpactLevel.LOW);
            context.setPriority(ReleaseAnalysis.Priority.LOW);
        }

        // Enhance classification based on PR content
        enhanceClassificationFromContent(context, prTitle, prDescription);

        // Determine if this needs special tracking
        context.setRequiresReleaseTracking(shouldTrackRelease(context));

        log.info("Classified release: type={}, impact={}, tracking={}",
                context.getReleaseType(), context.getImpactLevel(), context.isRequiresReleaseTracking());

        return context;
    }

    private void enhanceClassificationFromContent(ReleaseAnalysis.ReleaseContext context, String title, String description) {
        String content = (title + " " + (description != null ? description : "")).toLowerCase();

        // Look for breaking changes
        if (content.contains("breaking") || content.contains("break") || content.contains("major")) {
            context.setImpactLevel(ReleaseAnalysis.ImpactLevel.HIGH);
            if (context.getPriority() == ReleaseAnalysis.Priority.LOW) {
                context.setPriority(ReleaseAnalysis.Priority.MEDIUM);
            }
        }

        // Look for database changes
        if (content.contains("migration") || content.contains("database") || content.contains("schema")) {
            context.setHasDatabaseChanges(true);
            if (context.getImpactLevel() == ReleaseAnalysis.ImpactLevel.LOW) {
                context.setImpactLevel(ReleaseAnalysis.ImpactLevel.MEDIUM);
            }
        }

        // Look for API changes
        if (content.contains("api") || content.contains("endpoint") || content.contains("rest")) {
            context.setHasApiChanges(true);
        }

        // Look for security changes
        if (content.contains("security") || content.contains("auth") || content.contains("permission")) {
            context.setHasSecurityChanges(true);
            if (context.getImpactLevel() == ReleaseAnalysis.ImpactLevel.LOW) {
                context.setImpactLevel(ReleaseAnalysis.ImpactLevel.MEDIUM);
            }
        }

        // Look for configuration changes
        if (content.contains("config") || content.contains("property") || content.contains("environment")) {
            context.setHasConfigChanges(true);
        }
    }

    private boolean shouldTrackRelease(ReleaseAnalysis.ReleaseContext context) {
        // Always track production releases, hotfixes, and release preparations
        return context.getReleaseType() == ReleaseAnalysis.ReleaseType.PRODUCTION_RELEASE ||
               context.getReleaseType() == ReleaseAnalysis.ReleaseType.HOTFIX ||
               context.getReleaseType() == ReleaseAnalysis.ReleaseType.RELEASE_PREPARATION ||
               context.getImpactLevel() == ReleaseAnalysis.ImpactLevel.HIGH ||
               context.getImpactLevel() == ReleaseAnalysis.ImpactLevel.CRITICAL ||
               context.isHasDatabaseChanges() ||
               context.isHasSecurityChanges();
    }
}