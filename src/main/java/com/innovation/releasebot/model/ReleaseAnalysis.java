package com.innovation.releasebot.model;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class ReleaseAnalysis {
    private StoryExtraction storyExtraction;
    private TechnicalImpact technicalImpact;
    private RiskAssessment riskAssessment;
    private ReleaseNotes releaseNotes;
    private List<WorkOrder> workOrders;
    private ReleaseContext releaseContext;
    private int confidence;

    @Data
    public static class StoryExtraction {
        private String storyId;
        private String epicId;
        private String businessValue;
        private String storyType;
        private List<String> acceptanceCriteria;
        private int estimatedPoints;
        private int confidence;
    }

    @Data
    public static class TechnicalImpact {
        private List<String> componentsAffected;
        private List<String> filesChanged;
        private boolean breakingChanges;
        private List<String> apiChanges;
        private boolean databaseChanges;
        private boolean configurationChanges;
        private DeploymentComplexity deploymentComplexity;
        private List<String> dependencies;
    }

    @Data
    public static class RiskAssessment {
        private int overallRisk; // 1-10 scale
        private int technicalRisk;
        private int businessRisk;
        private int operationalRisk;
        private List<Risk> topRisks;
        private List<String> mitigationSteps;
        private RollbackComplexity rollbackComplexity;
        private List<String> recommendedApprovers;
    }

    @Data
    public static class Risk {
        private String description;
        private int probability; // 1-5 scale
        private int impact; // 1-5 scale
        private int score; // probability * impact
        private String category;
        private String mitigation;
    }

    @Data
    public static class ReleaseNotes {
        private String userFacing;
        private String technical;
        private String breaking;
        private List<String> newFeatures;
        private List<String> bugFixes;
        private List<String> improvements;
        private List<String> knownIssues;
    }

    @Data
    public static class WorkOrder {
        private WorkOrderType type;
        private Priority priority;
        private String title;
        private String description;
        private List<String> approvers;
        private String estimatedDuration;
        private RiskLevel riskLevel;
        private List<String> prerequisites;
        private String schedulingNotes;
    }

    @Data
    public static class ReleaseContext {
        private ReleaseType releaseType;
        private String sourceBranch;
        private String targetBranch;
        private ImpactLevel impactLevel;
        private Priority priority;
        private boolean requiresReleaseTracking;
        private boolean hasDatabaseChanges;
        private boolean hasApiChanges;
        private boolean hasSecurityChanges;
        private boolean hasConfigChanges;
        private String releaseVersion;
        private String scheduledReleaseDate;
    }

    // Enums
    public enum ReleaseType {
        PRODUCTION_RELEASE,
        HOTFIX,
        RELEASE_PREPARATION,
        DEVELOPMENT_MERGE,
        FEATURE_MERGE,
        DIRECT_TO_MAIN
    }

    public enum ImpactLevel {
        CRITICAL,
        HIGH,
        MEDIUM,
        LOW
    }

    public enum Priority {
        CRITICAL,
        HIGH,
        MEDIUM,
        LOW
    }

    public enum DeploymentComplexity {
        SIMPLE,
        MODERATE,
        COMPLEX,
        VERY_COMPLEX
    }

    public enum RollbackComplexity {
        SIMPLE,
        MODERATE,
        COMPLEX,
        VERY_COMPLEX,
        IRREVERSIBLE
    }

    public enum WorkOrderType {
        DATABASE_MIGRATION,
        CONFIGURATION_CHANGE,
        SECURITY_REVIEW,
        PERFORMANCE_TESTING,
        LOAD_TESTING,
        ARCHITECTURE_REVIEW,
        DOCUMENTATION_UPDATE,
        DEPLOYMENT_COORDINATION,
        ROLLBACK_PLAN,
        MONITORING_SETUP
    }

    public enum RiskLevel {
        VERY_LOW,
        LOW,
        MEDIUM,
        HIGH,
        VERY_HIGH
    }
}