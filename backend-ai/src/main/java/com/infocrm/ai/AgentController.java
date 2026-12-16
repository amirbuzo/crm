package com.infocrm.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

/** No-credential route for the private/loopback development agent; CRM routes remain authenticated. */
@RestController
@RequestMapping("/api/agent")
public class AgentController {
  public record Request(@NotBlank @Size(max=1000) String question) {}

  private final AgentChatService service;
  public AgentController(AgentChatService service) { this.service=service; }

  @PostMapping("/chat")
  public AgentChatService.Reply chat(@Valid @RequestBody Request request) {
    return service.chat(request.question());
  }
}
