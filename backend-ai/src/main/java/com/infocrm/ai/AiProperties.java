package com.infocrm.ai;

import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties("ai")
@Validated
public record AiProperties(
    @NotBlank String jwtSecret,
    @NotBlank String issuer,
    @NotBlank String tenant,
    @NotBlank String tenantClaim,
    boolean requireTenantClaim,
    @NotBlank String modelTag,
    @NotBlank String ollamaBaseUrl,
    @Min(512) @Max(4096) int contextTokens,
    @Min(32) @Max(1024) int outputTokens,
    @Min(1) @Max(2) int concurrency,
    @Min(1) @Max(600) int timeoutSeconds,
    @Min(1) @Max(8) int maxToolRounds,
    @Min(30) int conversationTtlSeconds,
    @Min(1) int maxConversations,
    @Min(1) int maxConversationsPerUser) {}
