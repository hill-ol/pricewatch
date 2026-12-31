package io.github.hillol.pricewatch.service;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.codes.PromoCodeService;
import io.github.hillol.pricewatch.service.mail.Notifier;
import io.github.hillol.pricewatch.service.store.PriceSources;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class PriceCheckService {

  private static final Logger log = LoggerFactory.getLogger(PriceCheckService.class);

  private final WatchedItemRepository watchedItemRepository;
  private final PriceCheckRepository priceCheckRepository;
  private final PriceSources priceSources;
  private final Notifier notifier;
  private final PromoCodeService promoCodes;

  public PriceCheckService(
      WatchedItemRepository watchedItemRepository,
      PriceCheckRepository priceCheckRepository,
      PriceSources priceSources,
      Notifier notifier,
      PromoCodeService promoCodes) {
    this.watchedItemRepository = watchedItemRepository;
    this.priceCheckRepository = priceCheckRepository;
    this.priceSources = priceSources;
    this.notifier = notifier;
    this.promoCodes = promoCodes;
  }

  @Scheduled(initialDelayString = "PT10S", fixedDelayString = "${pricewatch.check-interval:PT6H}")
  public void checkAll() {
    List<WatchedItem> items = watchedItemRepository.findAllToCheck();
    log.info("Checking {} watched items", items.size());

    for (WatchedItem item : items) {
      try {
        checkOne(item);
      } catch (RuntimeException e) {
        log.warn("Price check failed for {}: {}", item.getName(), e.getMessage());
      }
    }
  }

  /** Checks one item now, outside the schedule. */
  public void check(long itemId) {
    watchedItemRepository.findWithOwnerById(itemId).ifPresent(this::checkOne);
  }

  /** Records the price fetched while adding an item, so it shows right away without a second fetch. */
  public WatchedItem recordFirstPrice(WatchedItem item, BigDecimal price) {
    record(item, price);
    return watchedItemRepository.findWithOwnerById(item.getId()).orElse(item);
  }

  private void checkOne(WatchedItem snapshot) {
    // Fetch before reloading, so a target change made during the slow fetch isn't overwritten.
    BigDecimal price = priceSources.forItem(snapshot)
        .fetchPrice(snapshot.getStoreDomain(), snapshot.getProductRef());
    promoCodes.recheckWorkingCodes(snapshot);
    record(snapshot, price);
  }

  private void record(WatchedItem snapshot, BigDecimal price) {
    Optional<WatchedItem> current = watchedItemRepository.findWithOwnerById(snapshot.getId());
    if (current.isEmpty()) {
      log.info("{} was removed during the check, skipping", snapshot.getName());
      return;
    }
    WatchedItem item = current.get();

    priceCheckRepository.save(new PriceCheck(item, price, Instant.now()));
    item.setLastPrice(price);
    promoCodes.applyBestCode(item);
    handleAlert(item, item.getEffectivePrice());
    watchedItemRepository.save(item);
    log.info("{} is ${}, ${} with codes (target ${})",
        item.getName(), price, item.getEffectivePrice(), item.getTargetPrice());
  }

  private void handleAlert(WatchedItem item, BigDecimal price) {
    boolean atOrBelowTarget = price.compareTo(item.getTargetPrice()) <= 0;

    if (atOrBelowTarget && !item.isAlerted()) {
      AppUser owner = item.getOwner();
      if (owner == null) {
        log.info("{} has no owner yet, so no alert", item.getName());
        return;
      }
      if (owner.isDemo()) {
        // Nowhere to send it, but the item still shows as triggered.
        item.setAlerted(true);
        return;
      }
      try {
        notifier.sendPriceDrop(owner.getEmail(), item, price);
        item.setAlerted(true);
        log.info("Alert sent for {}", item.getName());
      } catch (RuntimeException e) {
        log.warn("Alert failed for {}, will retry next run: {}", item.getName(), e.getMessage());
      }
    } else if (!atOrBelowTarget && item.isAlerted()) {
      item.setAlerted(false);
    }
  }
}