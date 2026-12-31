package io.github.hillol.pricewatch.service.account;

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

  /** Deletes demo accounts older than a day, with everything in them. Returns their subjects. */
  @Transactional
  public List<String> deleteExpired(Instant now) {
    List<AppUser> expired = users.findByProviderAndCreatedAtBefore(AppUser.DEMO_PROVIDER, now.minus(LIFETIME));
    if (expired.isEmpty()) {
      return List.of();
    }
    List<Long> ids = expired.stream().map(AppUser::getId).toList();
    codes.deleteByOwnerIds(ids);
    priceChecks.deleteByOwnerIds(ids);
    items.deleteByOwnerIds(ids);
    users.deleteAllByIdInBatch(ids);
    return expired.stream().map(AppUser::getSubject).toList();
  }
}