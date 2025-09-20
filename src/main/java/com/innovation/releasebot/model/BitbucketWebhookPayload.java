package com.innovation.releasebot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BitbucketWebhookPayload {

    private String eventKey;
    private Instant date;
    private Actor actor;
    private PullRequest pullRequest;
    private Repository repository;
    private List<Change> changes;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Actor {
        private String name;
        private String emailAddress;
        private String displayName;
        private String slug;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PullRequest {
        private Long id;
        private String title;
        private String description;
        private String state;
        private boolean open;
        private boolean closed;
        private Long createdDate;
        private Long updatedDate;
        private Ref fromRef;
        private Ref toRef;
        private Author author;
        private List<Reviewer> reviewers;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Ref {
        private String id;
        private String displayId;
        private String latestCommit;
        private Repository repository;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Repository {
        private String slug;
        private Long id;
        private String name;
        private Project project;
        private Links links;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Project {
        private String key;
        private String name;
        private String description;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Author {
        private User user;
        private String role;
        private boolean approved;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Reviewer {
        private User user;
        private String role;
        private boolean approved;
        private String status;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class User {
        private String name;
        private String emailAddress;
        private String displayName;
        private String slug;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Change {
        private Ref ref;
        private String refId;
        private String fromHash;
        private String toHash;
        private String type;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Links {
        private List<Link> clone;
        private List<Link> self;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Link {
        private String href;
        private String name;
    }
}