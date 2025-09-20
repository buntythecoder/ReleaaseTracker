package com.innovation.releasebot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.innovation.releasebot.model.BitbucketWebhookPayload;
import com.innovation.releasebot.model.ReleaseAnalysis;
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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConfluenceService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${confluence.base-url}")
    private String confluenceBaseUrl;

    @Value("${confluence.username}")
    private String username;

    @Value("${confluence.api-token}")
    private String apiToken;

    @Value("${confluence.space-key}")
    private String spaceKey;

    @Value("${confluence.parent-page-id:}")
    private String parentPageId;

    public String createReleaseTrackingPage(BitbucketWebhookPayload payload, ReleaseAnalysis analysis,
                                          ReleaseAnalysis.ReleaseContext releaseContext) {
        try {
            String pageTitle = generatePageTitle(payload, releaseContext);
            String pageContent = generatePageContent(payload, analysis, releaseContext);

            Map<String, Object> pageData = new HashMap<>();
            pageData.put("type", "page");
            pageData.put("title", pageTitle);
            pageData.put("space", Map.of("key", spaceKey));

            Map<String, Object> body = new HashMap<>();
            body.put("storage", Map.of(
                    "value", pageContent,
                    "representation", "storage"
            ));
            pageData.put("body", body);

            if (parentPageId != null && !parentPageId.isEmpty()) {
                pageData.put("ancestors", new Object[]{Map.of("id", parentPageId)});
            }

            HttpHeaders headers = createAuthHeaders();
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(pageData, headers);

            String url = confluenceBaseUrl + "/rest/api/content";
            log.info("Creating Confluence page: {}", pageTitle);

            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                String responseBody = response.getBody();
                Map<String, Object> responseMap = objectMapper.readValue(responseBody, Map.class);
                String pageId = responseMap.get("id").toString();
                String pageUrl = confluenceBaseUrl + "/pages/viewpage.action?pageId=" + pageId;

                log.info("Confluence page created successfully: {}", pageUrl);
                return pageUrl;
            } else {
                log.error("Failed to create Confluence page, status: {}", response.getStatusCode());
                return null;
            }
        } catch (Exception e) {
            log.error("Error creating Confluence page", e);
            return null;
        }
    }

    private String generatePageTitle(BitbucketWebhookPayload payload, ReleaseAnalysis.ReleaseContext releaseContext) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String prTitle = payload.getPullRequest().getTitle();

        // Truncate title if too long
        if (prTitle.length() > 50) {
            prTitle = prTitle.substring(0, 47) + "...";
        }

        return String.format("[%s] %s - %s (%s)",
                releaseContext.getReleaseType(),
                prTitle,
                payload.getRepository().getName(),
                timestamp);
    }

    private String generatePageContent(BitbucketWebhookPayload payload, ReleaseAnalysis analysis,
                                     ReleaseAnalysis.ReleaseContext releaseContext) {
        StringBuilder content = new StringBuilder();

        // Page header with macro for better formatting
        content.append("<h1>Release Tracking - ").append(payload.getPullRequest().getTitle()).append("</h1>");

        // Executive Summary Panel
        content.append("<ac:structured-macro ac:name=\"panel\" ac:schema-version=\"1\">");
        content.append("<ac:parameter ac:name=\"bgColor\">#deebff</ac:parameter>");
        content.append("<ac:parameter ac:name=\"title\">📊 Executive Summary</ac:parameter>");
        content.append("<ac:rich-text-body>");
        content.append("<table>");
        content.append("<tbody>");
        content.append("<tr><td><strong>Release Type:</strong></td><td>").append(releaseContext.getReleaseType()).append("</td></tr>");
        content.append("<tr><td><strong>Impact Level:</strong></td><td>").append(releaseContext.getImpactLevel()).append("</td></tr>");
        content.append("<tr><td><strong>Risk Score:</strong></td><td>").append(analysis.getRiskAssessment().getOverallRisk()).append("/10</td></tr>");
        content.append("<tr><td><strong>Story ID:</strong></td><td>").append(analysis.getStoryExtraction().getStoryId() != null ?
                analysis.getStoryExtraction().getStoryId() : "Not identified").append("</td></tr>");
        content.append("<tr><td><strong>Author:</strong></td><td>").append(payload.getPullRequest().getAuthor().getUser().getDisplayName()).append("</td></tr>");
        content.append("<tr><td><strong>Repository:</strong></td><td>").append(payload.getRepository().getName()).append("</td></tr>");
        content.append("<tr><td><strong>Branches:</strong></td><td>").append(releaseContext.getSourceBranch())
                .append(" → ").append(releaseContext.getTargetBranch()).append("</td></tr>");
        content.append("</tbody>");
        content.append("</table>");
        content.append("</ac:rich-text-body>");
        content.append("</ac:structured-macro>");

        // Story Analysis
        content.append("<h2>📋 Story Analysis</h2>");
        addStoryAnalysisSection(content, analysis.getStoryExtraction());

        // Technical Impact
        content.append("<h2>⚙️ Technical Impact</h2>");
        addTechnicalImpactSection(content, analysis.getTechnicalImpact());

        // Risk Assessment
        content.append("<h2>⚠️ Risk Assessment</h2>");
        addRiskAssessmentSection(content, analysis.getRiskAssessment());

        // Work Orders
        if (analysis.getWorkOrders() != null && !analysis.getWorkOrders().isEmpty()) {
            content.append("<h2>📋 Required Work Orders</h2>");
            addWorkOrdersSection(content, analysis.getWorkOrders());
        }

        // Release Notes
        content.append("<h2>📝 Release Notes</h2>");
        addReleaseNotesSection(content, analysis.getReleaseNotes());

        // PR Details
        content.append("<h2>🔗 Pull Request Details</h2>");
        addPRDetailsSection(content, payload);

        // AI Analysis Metadata
        content.append("<h2>🤖 AI Analysis Metadata</h2>");
        addAnalysisMetadata(content, analysis);

        return content.toString();
    }

    private void addStoryAnalysisSection(StringBuilder content, ReleaseAnalysis.StoryExtraction storyExtraction) {
        content.append("<table>");
        content.append("<tbody>");
        content.append("<tr><td><strong>Story ID:</strong></td><td>").append(storyExtraction.getStoryId() != null ?
                storyExtraction.getStoryId() : "Not identified").append("</td></tr>");
        content.append("<tr><td><strong>Epic ID:</strong></td><td>").append(storyExtraction.getEpicId() != null ?
                storyExtraction.getEpicId() : "Not identified").append("</td></tr>");
        content.append("<tr><td><strong>Business Value:</strong></td><td>").append(storyExtraction.getBusinessValue() != null ?
                storyExtraction.getBusinessValue() : "Not specified").append("</td></tr>");
        content.append("<tr><td><strong>Story Type:</strong></td><td>").append(storyExtraction.getStoryType() != null ?
                storyExtraction.getStoryType() : "Not classified").append("</td></tr>");
        if (storyExtraction.getEstimatedPoints() > 0) {
            content.append("<tr><td><strong>Estimated Points:</strong></td><td>").append(storyExtraction.getEstimatedPoints()).append("</td></tr>");
        }
        content.append("</tbody>");
        content.append("</table>");

        if (storyExtraction.getAcceptanceCriteria() != null && !storyExtraction.getAcceptanceCriteria().isEmpty()) {
            content.append("<h3>Acceptance Criteria</h3>");
            content.append("<ul>");
            for (String criteria : storyExtraction.getAcceptanceCriteria()) {
                content.append("<li>").append(criteria).append("</li>");
            }
            content.append("</ul>");
        }
    }

    private void addTechnicalImpactSection(StringBuilder content, ReleaseAnalysis.TechnicalImpact technicalImpact) {
        content.append("<table>");
        content.append("<tbody>");
        content.append("<tr><td><strong>Breaking Changes:</strong></td><td>")
                .append(technicalImpact.isBreakingChanges() ? "⚠️ YES" : "✅ NO").append("</td></tr>");
        content.append("<tr><td><strong>Database Changes:</strong></td><td>")
                .append(technicalImpact.isDatabaseChanges() ? "⚠️ YES" : "✅ NO").append("</td></tr>");
        content.append("<tr><td><strong>Configuration Changes:</strong></td><td>")
                .append(technicalImpact.isConfigurationChanges() ? "⚠️ YES" : "✅ NO").append("</td></tr>");
        content.append("<tr><td><strong>Deployment Complexity:</strong></td><td>").append(technicalImpact.getDeploymentComplexity()).append("</td></tr>");
        content.append("</tbody>");
        content.append("</table>");

        if (technicalImpact.getComponentsAffected() != null && !technicalImpact.getComponentsAffected().isEmpty()) {
            content.append("<h3>Components Affected</h3>");
            content.append("<ul>");
            for (String component : technicalImpact.getComponentsAffected()) {
                content.append("<li>").append(component).append("</li>");
            }
            content.append("</ul>");
        }

        if (technicalImpact.getApiChanges() != null && !technicalImpact.getApiChanges().isEmpty()) {
            content.append("<h3>API Changes</h3>");
            content.append("<ul>");
            for (String apiChange : technicalImpact.getApiChanges()) {
                content.append("<li>").append(apiChange).append("</li>");
            }
            content.append("</ul>");
        }
    }

    private void addRiskAssessmentSection(StringBuilder content, ReleaseAnalysis.RiskAssessment riskAssessment) {
        // Risk overview table
        content.append("<table>");
        content.append("<tbody>");
        content.append("<tr><td><strong>Overall Risk:</strong></td><td>").append(getRiskDisplay(riskAssessment.getOverallRisk())).append("</td></tr>");
        content.append("<tr><td><strong>Technical Risk:</strong></td><td>").append(getRiskDisplay(riskAssessment.getTechnicalRisk())).append("</td></tr>");
        content.append("<tr><td><strong>Business Risk:</strong></td><td>").append(getRiskDisplay(riskAssessment.getBusinessRisk())).append("</td></tr>");
        content.append("<tr><td><strong>Operational Risk:</strong></td><td>").append(getRiskDisplay(riskAssessment.getOperationalRisk())).append("</td></tr>");
        content.append("<tr><td><strong>Rollback Complexity:</strong></td><td>").append(riskAssessment.getRollbackComplexity()).append("</td></tr>");
        content.append("</tbody>");
        content.append("</table>");

        // Top risks
        if (riskAssessment.getTopRisks() != null && !riskAssessment.getTopRisks().isEmpty()) {
            content.append("<h3>🚨 Top Risks</h3>");
            for (ReleaseAnalysis.Risk risk : riskAssessment.getTopRisks()) {
                content.append("<ac:structured-macro ac:name=\"panel\" ac:schema-version=\"1\">");
                content.append("<ac:parameter ac:name=\"bgColor\">#ffebe6</ac:parameter>");
                content.append("<ac:parameter ac:name=\"title\">").append(risk.getCategory()).append(" Risk</ac:parameter>");
                content.append("<ac:rich-text-body>");
                content.append("<p><strong>Description:</strong> ").append(risk.getDescription()).append("</p>");
                content.append("<p><strong>Risk Score:</strong> ").append(risk.getScore()).append(" (Probability: ")
                        .append(risk.getProbability()).append(", Impact: ").append(risk.getImpact()).append(")</p>");
                if (risk.getMitigation() != null) {
                    content.append("<p><strong>Mitigation:</strong> ").append(risk.getMitigation()).append("</p>");
                }
                content.append("</ac:rich-text-body>");
                content.append("</ac:structured-macro>");
            }
        }

        // Mitigation steps
        if (riskAssessment.getMitigationSteps() != null && !riskAssessment.getMitigationSteps().isEmpty()) {
            content.append("<h3>🛡️ Mitigation Steps</h3>");
            content.append("<ol>");
            for (String step : riskAssessment.getMitigationSteps()) {
                content.append("<li>").append(step).append("</li>");
            }
            content.append("</ol>");
        }

        // Recommended approvers
        if (riskAssessment.getRecommendedApprovers() != null && !riskAssessment.getRecommendedApprovers().isEmpty()) {
            content.append("<h3>👥 Recommended Approvers</h3>");
            content.append("<ul>");
            for (String approver : riskAssessment.getRecommendedApprovers()) {
                content.append("<li>").append(approver).append("</li>");
            }
            content.append("</ul>");
        }
    }

    private void addWorkOrdersSection(StringBuilder content, java.util.List<ReleaseAnalysis.WorkOrder> workOrders) {
        for (ReleaseAnalysis.WorkOrder workOrder : workOrders) {
            content.append("<ac:structured-macro ac:name=\"panel\" ac:schema-version=\"1\">");
            content.append("<ac:parameter ac:name=\"bgColor\">#fff2cc</ac:parameter>");
            content.append("<ac:parameter ac:name=\"title\">").append(workOrder.getType()).append(" - ").append(workOrder.getPriority()).append("</ac:parameter>");
            content.append("<ac:rich-text-body>");
            content.append("<p><strong>Title:</strong> ").append(workOrder.getTitle()).append("</p>");
            if (workOrder.getDescription() != null) {
                content.append("<p><strong>Description:</strong> ").append(workOrder.getDescription()).append("</p>");
            }
            content.append("<p><strong>Risk Level:</strong> ").append(workOrder.getRiskLevel()).append("</p>");
            if (workOrder.getEstimatedDuration() != null) {
                content.append("<p><strong>Estimated Duration:</strong> ").append(workOrder.getEstimatedDuration()).append("</p>");
            }
            if (workOrder.getApprovers() != null && !workOrder.getApprovers().isEmpty()) {
                content.append("<p><strong>Required Approvers:</strong> ").append(String.join(", ", workOrder.getApprovers())).append("</p>");
            }
            content.append("</ac:rich-text-body>");
            content.append("</ac:structured-macro>");
        }
    }

    private void addReleaseNotesSection(StringBuilder content, ReleaseAnalysis.ReleaseNotes releaseNotes) {
        if (releaseNotes.getUserFacing() != null && !releaseNotes.getUserFacing().isEmpty()) {
            content.append("<h3>👥 User-Facing Changes</h3>");
            content.append("<p>").append(releaseNotes.getUserFacing()).append("</p>");
        }

        if (releaseNotes.getTechnical() != null && !releaseNotes.getTechnical().isEmpty()) {
            content.append("<h3>🔧 Technical Changes</h3>");
            content.append("<p>").append(releaseNotes.getTechnical()).append("</p>");
        }

        if (releaseNotes.getNewFeatures() != null && !releaseNotes.getNewFeatures().isEmpty()) {
            content.append("<h3>✨ New Features</h3>");
            content.append("<ul>");
            for (String feature : releaseNotes.getNewFeatures()) {
                content.append("<li>").append(feature).append("</li>");
            }
            content.append("</ul>");
        }

        if (releaseNotes.getBugFixes() != null && !releaseNotes.getBugFixes().isEmpty()) {
            content.append("<h3>🐛 Bug Fixes</h3>");
            content.append("<ul>");
            for (String bugFix : releaseNotes.getBugFixes()) {
                content.append("<li>").append(bugFix).append("</li>");
            }
            content.append("</ul>");
        }

        if (releaseNotes.getBreaking() != null && !releaseNotes.getBreaking().isEmpty()) {
            content.append("<h3>⚠️ Breaking Changes</h3>");
            content.append("<p>").append(releaseNotes.getBreaking()).append("</p>");
        }
    }

    private void addPRDetailsSection(StringBuilder content, BitbucketWebhookPayload payload) {
        content.append("<table>");
        content.append("<tbody>");
        content.append("<tr><td><strong>PR ID:</strong></td><td>").append(payload.getPullRequest().getId()).append("</td></tr>");
        content.append("<tr><td><strong>Title:</strong></td><td>").append(payload.getPullRequest().getTitle()).append("</td></tr>");
        content.append("<tr><td><strong>Author:</strong></td><td>").append(payload.getPullRequest().getAuthor().getUser().getDisplayName()).append("</td></tr>");
        content.append("<tr><td><strong>Repository:</strong></td><td>").append(payload.getRepository().getName()).append("</td></tr>");
        content.append("<tr><td><strong>Project:</strong></td><td>").append(payload.getRepository().getProject().getName()).append("</td></tr>");
        content.append("</tbody>");
        content.append("</table>");

        if (payload.getPullRequest().getDescription() != null && !payload.getPullRequest().getDescription().isEmpty()) {
            content.append("<h3>Description</h3>");
            content.append("<p>").append(payload.getPullRequest().getDescription().replace("\n", "<br/>")).append("</p>");
        }
    }

    private void addAnalysisMetadata(StringBuilder content, ReleaseAnalysis analysis) {
        content.append("<table>");
        content.append("<tbody>");
        content.append("<tr><td><strong>AI Confidence:</strong></td><td>").append(analysis.getConfidence()).append("%</td></tr>");
        content.append("<tr><td><strong>Analysis Date:</strong></td><td>").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("</td></tr>");
        content.append("<tr><td><strong>System:</strong></td><td>ReleaseBot AI Analysis</td></tr>");
        content.append("</tbody>");
        content.append("</table>");
    }

    private String getRiskDisplay(int riskScore) {
        String emoji = riskScore >= 8 ? "🔴" : riskScore >= 6 ? "🟡" : "🟢";
        return emoji + " " + riskScore + "/10";
    }

    private HttpHeaders createAuthHeaders() {
        HttpHeaders headers = new HttpHeaders();
        String auth = username + ":" + apiToken;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
        headers.set("Authorization", "Basic " + encodedAuth);
        headers.set("Content-Type", "application/json");
        return headers;
    }
}