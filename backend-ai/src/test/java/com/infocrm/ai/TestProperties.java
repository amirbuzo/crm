package com.infocrm.ai;

final class TestProperties {
  static AiProperties create() {
    return new AiProperties(
        "test-secret-with-at-least-32-characters",
        "bond-crm",
        "crm",
        "tenant_id",
        false,
        "qwen3.5:9b",
        "http://localhost:11434",
        2048,
        384,
        2,
        10,
        4,
        60,
        20,
        10);
  }
}
