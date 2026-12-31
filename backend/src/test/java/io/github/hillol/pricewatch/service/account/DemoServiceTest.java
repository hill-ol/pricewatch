package io.github.hillol.pricewatch.service.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.PromoCodeRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.TestPropertySource;

/** Each test rolls back, so the demos one test makes don't count toward another's limit. */
@DataJpaTest
@Import({DemoService.class, DemoData.class, TestcontainersConfiguration.class})
@TestPropertySource(properties = "pricewatch.demo.max-active=3")
class DemoServiceTest {

  @Autowired private DemoService demos;
  @Autowired private AppUserRepository users;
  @Autowired private WatchedItemRepository items;
  @Autowired private PriceCheckRepository priceChecks;
  @Autowired private PromoCodeRepository codes;
  @Autowired private TestEntityManager entityManager;

  private final Instant now = Instant.parse("2026-12-21T12:00:00Z");

  private List<WatchedItem> itemsOf(AppUser user) {
    return items.findByOwnerId(user.getId(), Sort.by("id"));
  }

  @Test
  void aDemoStartsWithTheSampleItemsAndTheirHistory() {
    AppUser demo = demos.create(now);

    assertThat(demo.isDemo()).isTrue();
    List<WatchedItem> owned = itemsOf(demo);
    assertThat(owned).hasSize(DemoData.SAMPLES.size());
    assertThat(priceChecks.findByWatchedItemOrderByCheckedAtAsc(owned.getFirst())).hasSize(DemoData.HISTORY_DAYS + 1);

    WatchedItem blanket = owned.get(0);
    assertThat(blanket.getLastPrice()).isEqualByComparingTo("118.00");
    assertThat(blanket.isAlerted()).isTrue();

    WatchedItem pourOver = owned.get(1);
    assertThat(pourOver.getBestCode()).isEqualTo("WELCOME15");
    assertThat(pourOver.getEffectivePrice()).isEqualByComparingTo("61.20");
    assertThat(pourOver.isAlerted()).isFalse();

    WatchedItem bottle = owned.getLast();
    assertThat(bottle.getPlatform()).isEqualTo(StorePlatform.WOOCOMMERCE);
    assertThat(bottle.getProductRef()).isEqualTo("demo-water-bottle");
    assertThat(bottle.getProductUrl()).isEqualTo("https://trailhead-outfitters.example/product/water-bottle/");
    assertThat(bottle.getBestCode()).isNull();
  }

  @Test
  void refusesPastTheLimitOfRunningDemos() {
    for (int i = 0; i < 3; i++) {
      demos.create(now);
    }
    assertThatThrownBy(() -> demos.create(now)).isInstanceOf(DemoLimitException.class);

    // A day later the old ones no longer count.
    demos.create(now.plus(DemoService.LIFETIME).plusSeconds(1));
  }

  @Test
  void deletesDemosOlderThanADayWithEverythingInThem() {
    AppUser old = demos.create(now.minus(DemoService.LIFETIME).minus(Duration.ofMinutes(1)));
    AppUser fresh = demos.create(now);
    AppUser person = users.save(new AppUser("google", "person-" + now, "p@example.com", "P", null, now));
    WatchedItem kept = new WatchedItem(
        StorePlatform.SHOPIFY, "a.myshopify.com", "gid://shopify/ProductVariant/1", "Kept",
        new BigDecimal("10.00"), "https://a.example/p");
    kept.setOwner(person);
    items.save(kept);
    List<WatchedItem> oldItems = itemsOf(old);

    assertThat(demos.deleteExpired(now)).containsExactly(old.getSubject());

    // The bulk deletes skip Hibernate's cache of loaded rows, so clear it to see what's really left.
    entityManager.clear();
    assertThat(users.findById(old.getId())).isEmpty();
    assertThat(itemsOf(old)).isEmpty();
    assertThat(priceChecks.findByWatchedItemOrderByCheckedAtAsc(oldItems.getFirst())).isEmpty();
    assertThat(codes.findByWatchedItemOrderByAddedAtAsc(oldItems.get(1))).isEmpty();
    assertThat(itemsOf(fresh)).hasSize(DemoData.SAMPLES.size());
    assertThat(items.findById(kept.getId())).isPresent();
  }
}
