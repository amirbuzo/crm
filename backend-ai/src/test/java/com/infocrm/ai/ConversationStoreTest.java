package com.infocrm.ai;

import static org.assertj.core.api.Assertions.*;

import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ConversationStoreTest {
  @Test
  void ownerAndTenantAreEnforcedAndFailedNewConversationsAreDiscarded() {
    var store = new ConversationStore(TestProperties.create());
    var alice = new IdentityPolicy.Identity(1, 0, "crm");
    java.util.UUID id;
    try (var lease = store.acquire(alice, null, 1)) {
      id = lease.id;
      lease.commit("First question");
    }
    assertThatThrownBy(() -> store.acquire(new IdentityPolicy.Identity(2, 0, "crm"), id, 1))
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> store.acquire(new IdentityPolicy.Identity(1, 0, "other"), id, 1))
        .isInstanceOf(ResponseStatusException.class);
    try (var lease = store.acquire(alice, id, null)) {
      assertThat(lease.questions()).containsExactly("First question");
      assertThat(lease.clientId).isEqualTo(1);
    }
    java.util.UUID aborted;
    try (var lease = store.acquire(alice, null, 1)) {
      aborted = lease.id;
    }
    assertThatThrownBy(() -> store.acquire(alice, aborted, 1))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void concurrentUseOfOneConversationIsRejected() throws Exception {
    var store = new ConversationStore(TestProperties.create());
    var owner = new IdentityPolicy.Identity(1, 0, "crm");
    try (var lease = store.acquire(owner, null, 1);
        var executor = Executors.newSingleThreadExecutor()) {
      lease.commit("one");
      var future =
          executor.submit(
              () -> {
                try (var ignored = store.acquire(owner, lease.id, null)) {
                  return false;
                } catch (ResponseStatusException ex) {
                  return ex.getStatusCode().value() == 409;
                }
              });
      assertThat(future.get(3, TimeUnit.SECONDS)).isTrue();
    }
  }
}
