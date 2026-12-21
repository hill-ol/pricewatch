package io.github.hillol.pricewatch.service;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.PromoCodeRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Throwaway accounts for "Try the demo": each visitor gets their own, deleted after a day. */
@Service
public class DemoService {

  private static final Logger log = LoggerFactory.getLogger(DemoService.class);

  public static final Duration LIFETIME = Duration.ofHours(24);
  /** The .invalid domain can never receive mail. */
  static final String EMAIL = "demo@pricewatch.invalid";

  private final AppUserRepository users;
  private final WatchedItemRepository items;
  private final PriceCheckRepository priceChecks;
  private final PromoCodeRepository codes;
  private final DemoData data;
  private final int maxActive;

  public DemoService(
      AppUserRepository users,
      WatchedItemRepository items,
      PriceCheckRepository priceChecks,
      PromoCodeRepository codes,
      DemoData data,
      @Value("${pricewatch.demo.max-active:200}") int maxActive) {
    this.users = users;
    this.items = items;
    this.priceChecks = priceChecks;
    this.codes = codes;
    this.data = data;
    this.maxActive = maxActive;
  }

  @Transactional
  public AppUser create(Instant now) {
    if (users.countByProviderAndCreatedAtAfter(AppUser.DEMO_PROVIDER, now.minus(LIFETIME)) >= maxActive) {
      throw new DemoLimitException();
    }
    AppUser user = users.save(new AppUser(
        AppUser.DEMO_PROVIDER, UUID.randomUUID().toString(), EMAIL, "Demo visitor", null, now));
    data.addTo(user, now);
    return user;
  }

  @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1H")
  @Transactional
  public void deleteExpired() {
    int deleted = deleteExpired(Instant.now());
    if (deleted > 0) {
      log.info("Deleted {} expired demo accounts", deleted);
    }
  }

  /** Deletes demo accounts older than a day, with everything in them. Returns how many. */
  @Transactional
  public int deleteExpired(Instant now) {
    List<Long> ids = users.findIdsByProviderAndCreatedAtBefore(AppUser.DEMO_PROVIDER, now.minus(LIFETIME));
    if (ids.isEmpty()) {
      return 0;
    }
    codes.deleteByOwnerIds(ids);
    priceChecks.deleteByOwnerIds(ids);
    items.deleteByOwnerIds(ids);
    users.deleteAllByIdInBatch(ids);
    return ids.size();
  }
}