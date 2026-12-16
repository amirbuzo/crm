package com.infocrm.ai;

import java.util.List;

public interface LanguageModel extends AutoCloseable {
  enum ToolSet { AUTHENTICATED_CRM, UNAUTHENTICATED_AGENT }

  boolean ready();

  Session newSession();

  default Session newSession(ToolSet toolSet) {
    return newSession();
  }

  interface Session extends AutoCloseable {
    Harmony.Turn complete(List<Harmony.Message> messages, long deadlineNanos);

    @Override
    default void close() {}
  }

  @Override
  default void close() {}
}
