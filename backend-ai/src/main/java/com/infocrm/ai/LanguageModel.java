package com.infocrm.ai;

import java.util.List;
import java.util.Set;

public interface LanguageModel extends AutoCloseable {
  enum ToolSet { AUTHENTICATED_CRM, UNAUTHENTICATED_AGENT }

  boolean ready();

  Session newSession();

  default Session newSession(ToolSet toolSet) {
    return newSession();
  }

  default Session newSession(ToolSet toolSet, Set<String> allowedTools) {
    return newSession(toolSet);
  }

  interface Session extends AutoCloseable {
    Harmony.Turn complete(List<Harmony.Message> messages, long deadlineNanos);

    @Override
    default void close() {}
  }

  @Override
  default void close() {}
}
