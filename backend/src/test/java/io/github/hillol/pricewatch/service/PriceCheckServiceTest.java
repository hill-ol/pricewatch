package io.github.hillol.pricewatch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.codes.PromoCodeService;
import io.github.hillol.pricewatch.service.mail.Notifier;
import io.github.hillol.pricewatch.service.store.PriceSource;
import io.github.hillol.pricewatch.service.store.PriceSources;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PriceCheckServiceTest {

  @Mock private WatchedItemRepository watchedItemRepository;
  @Mock private PriceCheckRepository priceCheckRepository;
  @Mock private PriceSource priceSource;
  @Mock private PriceSource wooSource;
  @Mock private Notifier notifier;
  @Mock private PromoCodeService promoCodes;

  private PriceCheckService service;

  @BeforeEach
  void setUp() {
    when(priceSource.platform()).thenReturn(StorePlatform.SHOPIFY);
    when(wooSource.platform()).thenReturn(StorePlatform.WOOCOMMERCE);
    service = new PriceCheckService(watchedItemRepository, priceCheckRepository,
        new PriceSources(List.of(priceSource, wooSource)), notifier, promoCodes);
  }

  private static final AtomicLong ids = new AtomicLong();

  private static WatchedItem item(String name, String targetPrice) {
    WatchedItem item = new WatchedItem(
        StorePlatform.SHOPIFY,
        "example.myshopify.com",
        "gid://shopify/ProductVariant/" + name,
        name,
        new BigDecimal(targetPrice),
        "https://example.com/products/" + name);
    // Ids are normally assigned by the database; the service reloads items by id.
    ReflectionTestUtils.setField(item, "id", ids.incrementAndGet());
    // Alerts go to the owner, so each item's owner has an address made from its name.
    item.setOwner(new AppUser("google", name, name + "@example.com", "Someone", null, Instant.now()));
    return item;
  }

  /** The check loads these items, then reloads each by id before saving (unchanged here). */
  private void givenWatched(WatchedItem... items) {
    when(watchedItemRepository.findAllToCheck()).thenReturn(List.of(items));
    for (WatchedItem item : items) {
      // lenient: an item whose price fetch fails is never reloaded.
      lenient().when(watchedItemRepository.findWithOwnerById(item.getId())).thenReturn(Optional.of(item));
    }
  }

  private void givenCurrentPrice(WatchedItem item, String price) {
    when(priceSource.fetchPrice(item.getStoreDomain(), item.getProductRef()))
        .thenReturn(new BigDecimal(price));
  }

  @Test
  void recordsANewItemsFirstPriceWithoutFetchingAgain() {
    WatchedItem item = item("blanket", "100.00");
    when(watchedItemRepository.findWithOwnerById(item.getId())).thenReturn(Optional.of(item));

    WatchedItem checked = service.recordFirstPrice(item, new BigDecimal("90.00"));

    assertThat(checked.getLastPrice()).isEqualByComparingTo("90.00");
    verify(notifier).sendPriceDrop("blanket@example.com", item, new BigDecimal("90.00"));
    verify(priceSource, never()).fetchPrice(any(), any());
  }

  @Test
  void asksEachItemsOwnPlatformForItsPrice() {
    WatchedItem woo = new WatchedItem(
        StorePlatform.WOOCOMMERCE, "shop.example.com", "929988", "Bottle",
        new BigDecimal("20.00"), "https://shop.example.com/product/bottle/");
    ReflectionTestUtils.setField(woo, "id", ids.incrementAndGet());
    givenWatched(woo);
    when(wooSource.fetchPrice("shop.example.com", "929988")).thenReturn(new BigDecimal("18.99"));

    service.checkAll();

    assertThat(woo.getLastPrice()).isEqualByComparingTo("18.99");
    verify(priceSource, never()).fetchPrice(any(), any());
  }

  @Test
  void checksOneItemOnRequest() {
    WatchedItem item = item("blanket", "100.00");
    when(watchedItemRepository.findWithOwnerById(item.getId())).thenReturn(Optional.of(item));
    givenCurrentPrice(item, "90.00");

    service.check(item.getId());

    verify(notifier).sendPriceDrop("blanket@example.com", item, new BigDecimal("90.00"));
    verify(watchedItemRepository, never()).findAllToCheck();
  }

  @Test
  void sendsAlertWhenPriceDropsToTarget() {
    WatchedItem item = item("blanket", "100.00");
    givenWatched(item);
    givenCurrentPrice(item, "100.00");

    service.checkAll();

    verify(notifier).sendPriceDrop("blanket@example.com", item, new BigDecimal("100.00"));
    assertThat(item.isAlerted()).isTrue();
    assertThat(item.getLastPrice()).isEqualByComparingTo("100.00");
    verify(priceCheckRepository).save(any(PriceCheck.class));
    verify(watchedItemRepository).save(item);
  }

  @Test
  void doesNotAlertWhenPriceIsAboveTarget() {
    WatchedItem item = item("blanket", "100.00");
    givenWatched(item);
    givenCurrentPrice(item, "120.00");

    service.checkAll();

    verifyNoInteractions(notifier);
    assertThat(item.isAlerted()).isFalse();
    assertThat(item.getLastPrice()).isEqualByComparingTo("120.00");
  }

  @Test
  void doesNotAlertTwiceForSameDrop() {
    WatchedItem item = item("blanket", "100.00");
    item.setAlerted(true);
    givenWatched(item);
    givenCurrentPrice(item, "90.00");

    service.checkAll();

    verifyNoInteractions(notifier);
    assertThat(item.isAlerted()).isTrue();
  }

  @Test
  void resetsAlertWhenPriceRisesAboveTarget() {
    WatchedItem item = item("blanket", "100.00");
    item.setAlerted(true);
    givenWatched(item);
    givenCurrentPrice(item, "110.00");

    service.checkAll();

    verifyNoInteractions(notifier);
    assertThat(item.isAlerted()).isFalse();
  }

  @Test
  void leavesAlertUnsentWhenNotifierFailsSoNextRunRetries() {
    WatchedItem item = item("blanket", "100.00");
    givenWatched(item);
    givenCurrentPrice(item, "90.00");
    doThrow(new RuntimeException("SMTP down")).when(notifier).sendPriceDrop(any(), any(), any());

    service.checkAll();

    assertThat(item.isAlerted()).isFalse();
    assertThat(item.getLastPrice()).isEqualByComparingTo("90.00");
    verify(watchedItemRepository).save(item);
  }

  @Test
  void oneFailingItemDoesNotStopTheOthers() {
    WatchedItem broken = item("broken", "100.00");
    WatchedItem working = item("working", "100.00");
    givenWatched(broken, working);
    when(priceSource.fetchPrice(broken.getStoreDomain(), broken.getProductRef()))
        .thenThrow(new StoreUnavailableException("store is down"));
    givenCurrentPrice(working, "90.00");

    service.checkAll();

    verify(notifier).sendPriceDrop("working@example.com", working, new BigDecimal("90.00"));
    verify(notifier, never()).sendPriceDrop(any(), eq(broken), any());
    verify(watchedItemRepository, never()).save(broken);
  }

  @Test
  void eachAlertGoesToItsOwner() {
    WatchedItem mine = item("mine", "100.00");
    WatchedItem theirs = item("theirs", "100.00");
    givenWatched(mine, theirs);
    givenCurrentPrice(mine, "90.00");
    givenCurrentPrice(theirs, "90.00");

    service.checkAll();

    verify(notifier).sendPriceDrop("mine@example.com", mine, new BigDecimal("90.00"));
    verify(notifier).sendPriceDrop("theirs@example.com", theirs, new BigDecimal("90.00"));
  }

  @Test
  void anItemWithNoOwnerStaysArmedWithoutAnAlert() {
    WatchedItem item = item("blanket", "100.00");
    item.setOwner(null);
    givenWatched(item);
    givenCurrentPrice(item, "90.00");

    service.checkAll();

    verifyNoInteractions(notifier);
    assertThat(item.isAlerted()).isFalse();
  }

  @Test
  void aDemoItemAtItsTargetCountsAsAlertedWithoutAnEmail() {
    WatchedItem item = item("blanket", "100.00");
    item.setOwner(new AppUser(AppUser.DEMO_PROVIDER, "d", "demo@pricewatch.invalid", "Demo", null, Instant.now()));
    givenWatched(item);
    givenCurrentPrice(item, "90.00");

    service.checkAll();

    verifyNoInteractions(notifier);
    assertThat(item.isAlerted()).isTrue();
  }

  @Test
  void appliesPriceToFreshCopySoATargetChangeDuringTheCheckIsKept() {
    WatchedItem snapshot = item("blanket", "100.00");
    when(watchedItemRepository.findAllToCheck()).thenReturn(List.of(snapshot));
    givenCurrentPrice(snapshot, "90.00");
    // While the price was being fetched, the user lowered the target to 80.
    WatchedItem fresh = item("blanket", "80.00");
    ReflectionTestUtils.setField(fresh, "id", snapshot.getId());
    when(watchedItemRepository.findWithOwnerById(snapshot.getId())).thenReturn(Optional.of(fresh));

    service.checkAll();

    verify(watchedItemRepository).save(fresh);
    verify(watchedItemRepository, never()).save(snapshot);
    assertThat(fresh.getTargetPrice()).isEqualByComparingTo("80.00");
    assertThat(fresh.getLastPrice()).isEqualByComparingTo("90.00");
    verifyNoInteractions(notifier);
  }

  @Test
  void skipsItemRemovedDuringTheCheck() {
    WatchedItem item = item("blanket", "100.00");
    when(watchedItemRepository.findAllToCheck()).thenReturn(List.of(item));
    givenCurrentPrice(item, "90.00");
    when(watchedItemRepository.findWithOwnerById(item.getId())).thenReturn(Optional.empty());

    service.checkAll();

    verifyNoInteractions(priceCheckRepository, notifier);
    verify(watchedItemRepository, never()).save(any());
  }
}
