package com.infocrm.ai;

import java.util.concurrent.Semaphore;
import org.springframework.stereotype.Component;

/** One process-wide cap shared by authenticated and anonymous endpoint paths. */
@Component
public class InferenceLimiter {
  private final Semaphore permits;

  public InferenceLimiter(AiProperties properties) {
    permits = new Semaphore(properties.concurrency(), true);
  }

  public boolean tryAcquire() {
    return permits.tryAcquire();
  }

  public void release() {
    permits.release();
  }
}
