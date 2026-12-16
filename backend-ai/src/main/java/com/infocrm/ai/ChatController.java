package com.infocrm.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/assistant")
public class ChatController {
  public record Request(
      @NotBlank @Size(max = 1000) String question,
      @Positive Integer clientId,
      UUID conversationId) {}

  private final IdentityPolicy policy;
  private final ChatService service;

  public ChatController(IdentityPolicy policy, ChatService service) {
    this.policy = policy;
    this.service = service;
  }

  @PostMapping("/chat")
  public ChatService.Reply chat(
      @Valid @RequestBody Request request, @AuthenticationPrincipal Jwt jwt) {
    return service.chat(
        policy.fromJwt(jwt), request.question(), request.clientId(), request.conversationId());
  }
}
