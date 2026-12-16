package com.infocrm.ai;

import static org.springframework.http.HttpStatus.*;

import com.infocrm.ai.IdentityPolicy.Identity;
import java.time.*;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ConversationStore {
  private final AiProperties properties;
  private final Map<UUID, Entry> entries = new HashMap<>();

  public ConversationStore(AiProperties properties) {
    this.properties = properties;
  }

  static final class Entry {
    final Identity owner;
    final ReentrantLock lock = new ReentrantLock();
    final List<String> questions = new ArrayList<>();
    volatile Instant expires;
    Integer clientId;

    Entry(Identity owner, Instant expires) {
      this.owner = owner;
      this.expires = expires;
    }
  }

  public final class Lease implements AutoCloseable {
    public final UUID id;
    private final Entry entry;
    private final boolean created;
    public final Integer clientId;
    private boolean success;

    Lease(UUID id, Entry entry, boolean created, Integer clientId) {
      this.id = id;
      this.entry = entry;
      this.created = created;
      this.clientId = clientId;
    }

    public List<String> questions() {
      return entry.clientId != null && !Objects.equals(entry.clientId, clientId)
          ? List.of()
          : List.copyOf(entry.questions);
    }

    public void commit(String question) {
      entry.questions.add(question);
      while (entry.questions.size() > 2) entry.questions.removeFirst();
      entry.clientId = clientId;
      entry.expires = Instant.now().plusSeconds(properties.conversationTtlSeconds());
      success = true;
    }

    @Override
    public void close() {
      entry.lock.unlock();
      if (created && !success)
        synchronized (ConversationStore.this) {
          entries.remove(id, entry);
        }
    }
  }

  public synchronized Lease acquire(Identity identity, UUID requested, Integer clientId) {
    Instant now = Instant.now();
    entries
        .entrySet()
        .removeIf(e -> e.getValue().expires.isBefore(now) && !e.getValue().lock.isLocked());
    boolean created = requested == null;
    UUID id = created ? UUID.randomUUID() : requested;
    Entry entry;
    if (created) {
      if (entries.size() >= properties.maxConversations()
          || entries.values().stream()
                  .filter(
                      e ->
                          e.owner.userId() == identity.userId()
                              && e.owner.tenant().equals(identity.tenant()))
                  .count()
              >= properties.maxConversationsPerUser())
        throw new ResponseStatusException(
            TOO_MANY_REQUESTS,
            "Conversation quota reached; reuse a conversation or wait for expiry");
      entry = new Entry(identity, now.plusSeconds(properties.conversationTtlSeconds()));
      entries.put(id, entry);
    } else {
      entry = entries.get(id);
      if (entry == null
          || entry.owner.userId() != identity.userId()
          || !entry.owner.tenant().equals(identity.tenant()))
        throw new ResponseStatusException(NOT_FOUND, "Conversation unavailable");
    }
    if (!entry.lock.tryLock())
      throw new ResponseStatusException(CONFLICT, "Conversation already processing a request");
    return new Lease(id, entry, created, clientId == null ? entry.clientId : clientId);
  }
}
