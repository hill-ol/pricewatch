package io.github.hillol.pricewatch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.store.ResolvedProduct;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** Runs the service against a real Postgres, so queries and cascades are exercised. */
@DataJpaTest
@Import({WatchedItemService.class, TestcontainersConfiguration.class})
class WatchedItemServiceTest {

  @Autowired private WatchedItemService service;
  @Autowired private WatchedItemRepository items;
  @Autowired private PriceCheckRepository priceChecks;
  @Autowired private AppUserRepository users;
  @Autowired private TestEntityManager entityManager;

  private long me;
  private long someoneElse;

  @BeforeEach
  void twoUsers() {
    me = users.save(new AppUser("google", "me", "me@example.com", "Me", null, Instant.now())).getId();
    someoneElse = users.save(new AppUser("google", "other", "other@example.com", "Other", null, Instant.now())).getId();
  }

  private static final ResolvedProduct BLANKET = new ResolvedProduct(
      StorePlatform.SHOPIFY, "example.myshopify.com", "gid://shopify/ProductVariant/1",
      "https://example.com/p", new BigDecimal("120.00"));

  private WatchedItem createBlanket(long userId, String name, String targetPrice) {
    return service.create(userId, BLANKET, name, new BigDecimal(targetPrice));
  }

  private WatchedItem createBlanket(String name, String targetPrice) {
    return createBlanket(me, name, targetPrice);
  }

  private void recordCheck(WatchedItem item, String price, String checkedAt) {
    priceChecks.save(new PriceCheck(item, new BigDecimal(price), Instant.parse(checkedAt)));
  }

  @Test
  void createSavesAndAssignsAnId() {
    WatchedItem created = createBlanket("Blanket", "100.00");

    assertThat(created.getId()).isNotNull();
    assertThat(items.findById(created.getId()).orElseThrow().getOwner().getId()).isEqualTo(me);
  }

  @Test
  void savesThePlatformAndProductRef() {
    ResolvedProduct bottle = new ResolvedProduct(StorePlatform.WOOCOMMERCE, "shop.example.com", "929988",
        "https://shop.example.com/product/bottle/", new BigDecimal("18.99"));

    long id = service.create(me, bottle, "Bottle", new BigDecimal("15.00")).getId();
    // Without clearing, findById returns the cached object instead of reading the columns back.
    entityManager.flush();
    entityManager.clear();

    WatchedItem saved = items.findById(id).orElseThrow();
    assertThat(saved.getPlatform()).isEqualTo(StorePlatform.WOOCOMMERCE);
    assertThat(saved.getProductRef()).isEqualTo("929988");
  }

  @Test
  void findAllReturnsOnlyMyItemsInCreationOrder() {
    createBlanket("First", "100.00");
    createBlanket(someoneElse, "Theirs", "100.00");
    createBlanket("Second", "100.00");
    createBlanket("Third", "100.00");

    assertThat(service.findAll(me))
        .extracting(WatchedItem::getName)
        .containsExactly("First", "Second", "Third");
  }

  @Test
  void historyIsOldestFirst() {
    WatchedItem item = createBlanket("Blanket", "100.00");
    recordCheck(item, "95.00", "2026-11-02T00:00:00Z");
    recordCheck(item, "120.00", "2026-11-01T00:00:00Z");

    assertThat(service.history(me, item.getId()))
        .extracting(PriceCheck::getPrice)
        .usingElementComparator(BigDecimal::compareTo)
        .containsExactly(new BigDecimal("120.00"), new BigDecimal("95.00"));
  }

  @Test
  void updateTargetPriceSavesTheNewTarget() {
    WatchedItem item = createBlanket("Blanket", "100.00");

    service.updateTargetPrice(me, item.getId(), new BigDecimal("80.00"));

    assertThat(items.findById(item.getId()).orElseThrow().getTargetPrice())
        .isEqualByComparingTo("80.00");
  }

  @Test
  void deleteRemovesTheItemAndOnlyItsHistory() {
    WatchedItem doomed = createBlanket("Doomed", "100.00");
    WatchedItem kept = createBlanket("Kept", "100.00");
    recordCheck(doomed, "99.00", "2026-11-01T00:00:00Z");
    recordCheck(kept, "98.00", "2026-11-01T00:00:00Z");

    service.delete(me, doomed.getId());

    assertThat(items.findById(doomed.getId())).isEmpty();
    assertThat(priceChecks.findAll())
        .extracting(check -> check.getWatchedItem().getName())
        .containsExactly("Kept");
  }

  @Test
  void unknownIdThrowsItemNotFoundEverywhere() {
    assertNotFoundEverywhere(999L);
  }

  @Test
  void someoneElsesItemLooksLikeItDoesNotExist() {
    WatchedItem theirs = createBlanket(someoneElse, "Theirs", "100.00");

    assertNotFoundEverywhere(theirs.getId());
    assertThat(items.findById(theirs.getId())).isPresent();
  }

  @Test
  void eachPersonCanWatchUpToTheLimit() {
    for (int i = 0; i < WatchedItemService.MAX_ITEMS_PER_USER; i++) {
      createBlanket("Item " + i, "100.00");
    }

    assertThatThrownBy(() -> createBlanket("One too many", "100.00")).isInstanceOf(ItemLimitException.class);
    assertThat(createBlanket(someoneElse, "Theirs", "100.00").getId()).isNotNull();
  }

  @Test
  void aDemoCanWatchFewerItems() {
    long demo = users.save(new AppUser(
        AppUser.DEMO_PROVIDER, "demo", "demo@example.com", "Demo visitor", null, Instant.now())).getId();
    for (int i = 0; i < WatchedItemService.MAX_ITEMS_PER_DEMO; i++) {
      createBlanket(demo, "Item " + i, "100.00");
    }

    assertThatThrownBy(() -> createBlanket(demo, "One too many", "100.00"))
        .isInstanceOf(ItemLimitException.class)
        .hasMessageContaining("up to " + WatchedItemService.MAX_ITEMS_PER_DEMO);
  }

  private void assertNotFoundEverywhere(long id) {
    assertThatThrownBy(() -> service.history(me, id)).isInstanceOf(ItemNotFoundException.class);
    assertThatThrownBy(() -> service.updateTargetPrice(me, id, BigDecimal.TEN))
        .isInstanceOf(ItemNotFoundException.class);
    assertThatThrownBy(() -> service.delete(me, id)).isInstanceOf(ItemNotFoundException.class);
  }
}
