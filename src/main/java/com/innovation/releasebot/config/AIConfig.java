package com.innovation.releasebot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "ai")
@Data
public class AIConfig {
    private String provider = "GITHUB_COPILOT";
    private String endpoint = "https://api.github.com";
    private String apiKey;
    private String model = "gpt-4";
    private int maxTokens = 3000;
    private double temperature = 0.3;
    private boolean enabled = true;
}