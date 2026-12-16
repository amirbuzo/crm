package com.infocrm.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class OllamaLanguageModelTest {
  private final ObjectMapper mapper = new ObjectMapper();

  @Test
  void removesQwenAnalysisAndReturnsOnlyTheUserFacingAnswer() throws Exception {
    var message =
        mapper.readTree(
            """
            {"content":"Private deliberation about the CRM records.\\n</think>\\n\\nThere are exactly 4 active clients."}
            """).path("content");
    assertThat(OllamaLanguageModel.userFacingText(mapper.createObjectNode().set("content", message)))
        .isEqualTo("There are exactly 4 active clients.");
  }

  @Test
  void withholdsIncompleteThinkingInsteadOfReturningIt() throws Exception {
    var message = mapper.readTree("{\"content\":\"<think>unfinished reasoning\"}");
    assertThat(OllamaLanguageModel.userFacingText(message)).isEmpty();
  }

  @Test
  void leavesOrdinaryResponsesIntact() throws Exception {
    var message = mapper.readTree("{\"content\":\"There are 4 active clients.\"}");
    assertThat(OllamaLanguageModel.userFacingText(message)).isEqualTo("There are 4 active clients.");
  }
}
