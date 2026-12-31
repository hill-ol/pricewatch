package io.github.hillol.pricewatch.security;

import io.github.hillol.pricewatch.service.account.DemoService;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/** Every hour, deletes demo accounts older than a day and signs their browsers out. */
@Component
public class DemoCleanup {

  private static final Logger log = LoggerFactory.getLogger(DemoCleanup.class);

  private final DemoService demos;
  private final FindByIndexNameSessionRepository<? extends Session> sessions;

  public DemoCleanup(DemoService demos, FindByIndexNameSessionRepository<? extends Session> sessions) {
    this.demos = demos;
    this.sessions = sessions;
  }

  @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1H")
  public void run() {
    run(Instant.now());
  }

  public void run(Instant now) {
    List<String> subjects = demos.deleteExpired(now);
    for (String subject : subjects) {
      sessions.findByPrincipalName(subject).keySet().forEach(sessions::deleteById);
    }
    if (!subjects.isEmpty()) {
      log.info("Deleted {} expired demo accounts", subjects.size());
    }
  }
}