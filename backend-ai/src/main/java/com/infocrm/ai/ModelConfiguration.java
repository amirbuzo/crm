package com.infocrm.ai;

import org.springframework.boot.actuate.health.*;
import org.springframework.context.annotation.*;

@Configuration
public class ModelConfiguration {
  @Bean
  public OllamaLanguageModel languageModel(
      AiProperties properties, com.fasterxml.jackson.databind.ObjectMapper mapper) {
    return new OllamaLanguageModel(properties, mapper);
  }

  @Bean
  public HealthIndicator ollamaModel(LanguageModel model) {
    return () -> model.ready() ? Health.up().build() : Health.down().build();
  }

  @Bean
  public HealthIndicator approvedReadOnly(ReadOnlyDatabase database) {
    return () -> {
      try {
        database.verify();
        return Health.up().build();
      } catch (Exception ex) {
        return Health.down().build();
      }
    };
  }
}
