package io.github.hillol.pricewatch.service;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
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
  private final PriceSource priceSource;
  private final Notifier notifier;
  private final PromoCodeService promoCodes;

  public PriceCheckService(
      WatchedItemRepository watchedItemRepository,
      PriceCheckRepository priceCheckRepository,
      PriceSource priceSource,
      Notifier notifier,
      PromoCodeService promoCodes) {
    this.watchedItemRepository = watchedItemRepository;
    this.priceCheckRepository = priceCheckRepository;
    this.priceSource = priceSource;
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

  /**
   * Checks a just-added item, so it shows a price (and alerts) without waiting for the next run.
   * Returns the item as saved; if the store can't be reached, returns it unchecked.
   */
  public WatchedItem checkNew(WatchedItem item) {
    try {
      checkOne(item);
    } catch (RuntimeException e) {
      log.warn("First price check failed for {}, the next run will retry: {}", item.getName(), e.getMessage());
    }
    return watchedItemRepository.findWithOwnerById(item.getId()).orElse(item);
  }

  private void checkOne(WatchedItem snapshot) {
    // The fetch is the slow part, so do it before reloading the item. Applying the result to
    // a fresh copy keeps any target change made in the meantime instead of overwriting it.
    BigDecimal price = priceSource.fetchPrice(snapshot.getStoreDomain(), snapshot.getVariantId());
    promoCodes.recheckWorkingCodes(snapshot);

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