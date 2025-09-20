package com.innovation.releasebot.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.innovation.releasebot.config.AIConfig;
import com.innovation.releasebot.model.BitbucketWebhookPayload;
import com.innovation.releasebot.model.ReleaseAnalysis;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class AIAnalysisService {

    private final RestTemplate restTemplate;
    private final AIConfig aiConfig;
    private final ObjectMapper objectMapper;

    private static final Pattern STORY_ID_PATTERN = Pattern.compile("(US|STORY|TICKET)-?\\d+", Pattern.CASE_INSENSITIVE);
    private static final Pattern EPIC_ID_PATTERN = Pattern.compile("(EPIC|EP)-?\\d+", Pattern.CASE_INSENSITIVE);

    public ReleaseAnalysis analyzeRelease(BitbucketWebhookPayload payload, String diffContent,
                                         ReleaseAnalysis.ReleaseContext releaseContext) {
        log.info("Starting AI analysis for PR: {}", payload.getPullRequest().getId());

        try {
            // Build comprehensive context for AI analysis
            String analysisPrompt = buildAnalysisPrompt(payload, diffContent, releaseContext);

            // Call AI service (OpenAI/Azure OpenAI)
            String aiResponse = callAIService(analysisPrompt);

            // Parse AI response and build analysis
            ReleaseAnalysis analysis = parseAIResponse(aiResponse);

            // Enhance with extracted information
            enhanceWithExtractedInfo(analysis, payload, releaseContext);

            // Validate and adjust analysis
            validateAndAdjustAnalysis(analysis, releaseContext);

            log.info("AI analysis completed with confidence: {}", analysis.getConfidence());
            return analysis;

        } catch (Exception e) {
            log.error("Error during AI analysis, falling back to basic analysis", e);
            return createFallbackAnalysis(payload, releaseContext);
        }
    }

    private String buildAnalysisPrompt(BitbucketWebhookPayload payload, String diffContent,
                                     ReleaseAnalysis.ReleaseContext releaseContext) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("## Code Release Analysis Request\n\n");
        prompt.append("You are a senior software engineer and release manager. ");
        prompt.append("Analyze this pull request for comprehensive release tracking.\n\n");

        // PR Context
        prompt.append("### Pull Request Details\n");
        prompt.append("**Title:** ").append(payload.getPullRequest().getTitle()).append("\n");
        prompt.append("**Description:** ").append(payload.getPullRequest().getDescription() != null ?
                     payload.getPullRequest().getDescription() : "No description provided").append("\n");
        prompt.append("**Author:** ").append(payload.getPullRequest().getAuthor().getUser().getDisplayName()).append("\n");
        prompt.append("**Repository:** ").append(payload.getRepository().getName()).append("\n");
        prompt.append("**Project:** ").append(payload.getRepository().getProject().getName()).append("\n");

        // Release Context
        prompt.append("\n### Release Context\n");
        prompt.append("**Source Branch:** ").append(releaseContext.getSourceBranch()).append("\n");
        prompt.append("**Target Branch:** ").append(releaseContext.getTargetBranch()).append("\n");
        prompt.append("**Release Type:** ").append(releaseContext.getReleaseType()).append("\n");
        prompt.append("**Impact Level:** ").append(releaseContext.getImpactLevel()).append("\n");

        // Code Changes (truncated for token limits)
        prompt.append("\n### Code Changes Summary\n");
        if (diffContent != null && !diffContent.isEmpty()) {
            String truncatedDiff = truncateForTokenLimit(diffContent, 8000);
            prompt.append("```diff\n").append(truncatedDiff).append("\n```\n");
        } else {
            prompt.append("*Diff content not available*\n");
        }

        // Analysis Request
        prompt.append("\n### Analysis Requirements\n");
        prompt.append("Provide a comprehensive JSON response with the following structure:\n\n");
        prompt.append(getAnalysisJsonSchema());

        prompt.append("\n### Important Guidelines\n");
        prompt.append("- Extract story/epic IDs from title and description\n");
        prompt.append("- Assess technical and business risks realistically (1-10 scale)\n");
        prompt.append("- Identify breaking changes and their impact\n");
        prompt.append("- Generate appropriate work orders based on change complexity\n");
        prompt.append("- Provide actionable mitigation steps\n");
        prompt.append("- Consider the release type and target branch in risk assessment\n");
        prompt.append("- Provide confidence scores for your analysis\n\n");
        prompt.append("**Respond with valid JSON only.**");

        return prompt.toString();
    }

    private String getAnalysisJsonSchema() {
        return """
            {
              "storyExtraction": {
                "storyId": "US-123 or extracted ID",
                "epicId": "EPIC-456 or extracted ID",
                "businessValue": "Clear business impact description",
                "storyType": "feature|bugfix|improvement|hotfix",
                "acceptanceCriteria": ["criterion 1", "criterion 2"],
                "estimatedPoints": 5,
                "confidence": 85
              },
              "technicalImpact": {
                "componentsAffected": ["UserService", "Database", "API"],
                "filesChanged": ["UserController.java", "user.sql"],
                "breakingChanges": true,
                "apiChanges": ["New endpoint: /api/users/preferences"],
                "databaseChanges": true,
                "configurationChanges": false,
                "deploymentComplexity": "MODERATE",
                "dependencies": ["Redis", "PostgreSQL"]
              },
              "riskAssessment": {
                "overallRisk": 7,
                "technicalRisk": 6,
                "businessRisk": 8,
                "operationalRisk": 5,
                "topRisks": [
                  {
                    "description": "Database migration affects 100K+ users",
                    "probability": 3,
                    "impact": 4,
                    "category": "TECHNICAL",
                    "mitigation": "Test on staging with production data volume"
                  }
                ],
                "mitigationSteps": ["Step 1", "Step 2"],
                "rollbackComplexity": "MODERATE",
                "recommendedApprovers": ["DBA_TEAM", "SECURITY_TEAM"]
              },
              "releaseNotes": {
                "userFacing": "Users can now save preferences",
                "technical": "Added user preferences API and database table",
                "breaking": "No breaking changes",
                "newFeatures": ["User preference management"],
                "bugFixes": [],
                "improvements": ["Better user experience"],
                "knownIssues": []
              },
              "workOrders": [
                {
                  "type": "DATABASE_MIGRATION",
                  "priority": "HIGH",
                  "title": "User Preferences Table Migration",
                  "description": "Create user_preferences table",
                  "approvers": ["DBA_TEAM"],
                  "estimatedDuration": "15 minutes",
                  "riskLevel": "MEDIUM"
                }
              ],
              "confidence": 90
            }
            """;
    }

    private String callAIService(String prompt) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Content-Type", "application/json");
        headers.set("Authorization", "Bearer " + aiConfig.getApiKey());
        headers.set("Accept", "application/vnd.github+json");
        headers.set("X-GitHub-Api-Version", "2022-11-28");

        Map<String, Object> requestBody = new HashMap<>();
        List<Map<String, String>> messages = new ArrayList<>();

        // System message
        Map<String, String> systemMessage = new HashMap<>();
        systemMessage.put("role", "system");
        systemMessage.put("content", "You are GitHub Copilot analyzing code changes for release tracking. Provide detailed, accurate analysis in the requested JSON format.");
        messages.add(systemMessage);

        // User message
        Map<String, String> userMessage = new HashMap<>();
        userMessage.put("role", "user");
        userMessage.put("content", prompt);
        messages.add(userMessage);

        requestBody.put("messages", messages);
        requestBody.put("model", aiConfig.getModel());
        requestBody.put("max_tokens", aiConfig.getMaxTokens());
        requestBody.put("temperature", aiConfig.getTemperature());

        // GitHub Copilot Chat API endpoint
        String url = aiConfig.getEndpoint() + "/copilot/chat/completions";

        log.info("Calling GitHub Copilot API: {}", url);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                return extractContentFromResponse(response.getBody(), "github-copilot");
            } else {
                throw new RuntimeException("GitHub Copilot API call failed: " + response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("Error calling GitHub Copilot API", e);
            throw new RuntimeException("Failed to call GitHub Copilot API: " + e.getMessage(), e);
        }
    }

    private String extractContentFromResponse(String responseBody, String provider) {
        try {
            JsonNode rootNode = objectMapper.readTree(responseBody);
            return rootNode.path("choices").get(0).path("message").path("content").asText();
        } catch (JsonProcessingException e) {
            log.error("Error parsing AI response", e);
            throw new RuntimeException("Failed to parse AI response", e);
        }
    }

    private ReleaseAnalysis parseAIResponse(String aiResponse) {
        try {
            // Clean the response to extract JSON
            String cleanJson = extractJsonFromResponse(aiResponse);
            return objectMapper.readValue(cleanJson, ReleaseAnalysis.class);
        } catch (Exception e) {
            log.error("Error parsing AI response JSON: {}", aiResponse, e);
            throw new RuntimeException("Failed to parse AI analysis response", e);
        }
    }

    private String extractJsonFromResponse(String response) {
        // Remove markdown code blocks and other formatting
        String cleaned = response.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7);
        }
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }

        // Find JSON object boundaries
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');

        if (start != -1 && end != -1 && end > start) {
            return cleaned.substring(start, end + 1);
        }

        return cleaned.trim();
    }

    private void enhanceWithExtractedInfo(ReleaseAnalysis analysis, BitbucketWebhookPayload payload,
                                        ReleaseAnalysis.ReleaseContext releaseContext) {
        // Extract story/epic IDs if not found by AI
        if (analysis.getStoryExtraction() == null) {
            analysis.setStoryExtraction(new ReleaseAnalysis.StoryExtraction());
        }

        String title = payload.getPullRequest().getTitle();
        String description = payload.getPullRequest().getDescription();
        String combinedText = title + " " + (description != null ? description : "");

        if (analysis.getStoryExtraction().getStoryId() == null || analysis.getStoryExtraction().getStoryId().isEmpty()) {
            Matcher storyMatcher = STORY_ID_PATTERN.matcher(combinedText);
            if (storyMatcher.find()) {
                analysis.getStoryExtraction().setStoryId(storyMatcher.group());
            }
        }

        if (analysis.getStoryExtraction().getEpicId() == null || analysis.getStoryExtraction().getEpicId().isEmpty()) {
            Matcher epicMatcher = EPIC_ID_PATTERN.matcher(combinedText);
            if (epicMatcher.find()) {
                analysis.getStoryExtraction().setEpicId(epicMatcher.group());
            }
        }

        // Set release context
        analysis.setReleaseContext(releaseContext);
    }

    private void validateAndAdjustAnalysis(ReleaseAnalysis analysis, ReleaseAnalysis.ReleaseContext releaseContext) {
        // Ensure confidence is reasonable
        if (analysis.getConfidence() < 1 || analysis.getConfidence() > 100) {
            analysis.setConfidence(75); // Default confidence
        }

        // Adjust risk based on release type
        if (releaseContext.getReleaseType() == ReleaseAnalysis.ReleaseType.HOTFIX) {
            if (analysis.getRiskAssessment().getOverallRisk() < 6) {
                analysis.getRiskAssessment().setOverallRisk(Math.min(analysis.getRiskAssessment().getOverallRisk() + 2, 10));
            }
        }

        // Ensure work orders exist for high-risk changes
        if (analysis.getRiskAssessment().getOverallRisk() >= 7 &&
            (analysis.getWorkOrders() == null || analysis.getWorkOrders().isEmpty())) {
            analysis.setWorkOrders(generateDefaultWorkOrders(releaseContext));
        }
    }

    private ReleaseAnalysis createFallbackAnalysis(BitbucketWebhookPayload payload,
                                                  ReleaseAnalysis.ReleaseContext releaseContext) {
        log.info("Creating fallback analysis for PR: {}", payload.getPullRequest().getId());

        ReleaseAnalysis analysis = new ReleaseAnalysis();
        analysis.setConfidence(60); // Lower confidence for fallback

        // Basic story extraction
        ReleaseAnalysis.StoryExtraction storyExtraction = new ReleaseAnalysis.StoryExtraction();
        String title = payload.getPullRequest().getTitle();
        Matcher storyMatcher = STORY_ID_PATTERN.matcher(title);
        if (storyMatcher.find()) {
            storyExtraction.setStoryId(storyMatcher.group());
        }
        storyExtraction.setBusinessValue("Extracted from PR: " + title);
        storyExtraction.setConfidence(50);
        analysis.setStoryExtraction(storyExtraction);

        // Basic technical impact
        ReleaseAnalysis.TechnicalImpact technicalImpact = new ReleaseAnalysis.TechnicalImpact();
        technicalImpact.setComponentsAffected(Arrays.asList(payload.getRepository().getName()));
        technicalImpact.setBreakingChanges(releaseContext.getReleaseType() == ReleaseAnalysis.ReleaseType.HOTFIX);
        technicalImpact.setDatabaseChanges(releaseContext.isHasDatabaseChanges());
        technicalImpact.setDeploymentComplexity(ReleaseAnalysis.DeploymentComplexity.MODERATE);
        analysis.setTechnicalImpact(technicalImpact);

        // Basic risk assessment
        ReleaseAnalysis.RiskAssessment riskAssessment = new ReleaseAnalysis.RiskAssessment();
        int baseRisk = switch (releaseContext.getImpactLevel()) {
            case CRITICAL -> 9;
            case HIGH -> 7;
            case MEDIUM -> 5;
            case LOW -> 3;
        };
        riskAssessment.setOverallRisk(baseRisk);
        riskAssessment.setTechnicalRisk(baseRisk);
        riskAssessment.setBusinessRisk(baseRisk - 1);
        riskAssessment.setOperationalRisk(baseRisk - 1);
        riskAssessment.setRollbackComplexity(ReleaseAnalysis.RollbackComplexity.MODERATE);
        analysis.setRiskAssessment(riskAssessment);

        // Basic release notes
        ReleaseAnalysis.ReleaseNotes releaseNotes = new ReleaseAnalysis.ReleaseNotes();
        releaseNotes.setUserFacing("Changes from PR: " + title);
        releaseNotes.setTechnical("Technical changes - see PR details");
        analysis.setReleaseNotes(releaseNotes);

        analysis.setReleaseContext(releaseContext);

        return analysis;
    }

    private List<ReleaseAnalysis.WorkOrder> generateDefaultWorkOrders(ReleaseAnalysis.ReleaseContext releaseContext) {
        List<ReleaseAnalysis.WorkOrder> workOrders = new ArrayList<>();

        if (releaseContext.isHasDatabaseChanges()) {
            ReleaseAnalysis.WorkOrder dbWorkOrder = new ReleaseAnalysis.WorkOrder();
            dbWorkOrder.setType(ReleaseAnalysis.WorkOrderType.DATABASE_MIGRATION);
            dbWorkOrder.setPriority(ReleaseAnalysis.Priority.HIGH);
            dbWorkOrder.setTitle("Database Migration Review");
            dbWorkOrder.setApprovers(Arrays.asList("DBA_TEAM"));
            dbWorkOrder.setRiskLevel(ReleaseAnalysis.RiskLevel.MEDIUM);
            workOrders.add(dbWorkOrder);
        }

        if (releaseContext.isHasSecurityChanges()) {
            ReleaseAnalysis.WorkOrder securityWorkOrder = new ReleaseAnalysis.WorkOrder();
            securityWorkOrder.setType(ReleaseAnalysis.WorkOrderType.SECURITY_REVIEW);
            securityWorkOrder.setPriority(ReleaseAnalysis.Priority.HIGH);
            securityWorkOrder.setTitle("Security Review");
            securityWorkOrder.setApprovers(Arrays.asList("SECURITY_TEAM"));
            securityWorkOrder.setRiskLevel(ReleaseAnalysis.RiskLevel.HIGH);
            workOrders.add(securityWorkOrder);
        }

        return workOrders;
    }

    private String truncateForTokenLimit(String content, int maxLength) {
        if (content.length() <= maxLength) {
            return content;
        }
        return content.substring(0, maxLength) + "\n... [Content truncated for analysis]";
    }
}