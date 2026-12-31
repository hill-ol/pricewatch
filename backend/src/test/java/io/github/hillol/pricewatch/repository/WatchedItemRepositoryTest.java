package io.github.hillol.pricewatch.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class WatchedItemRepositoryTest {

  @Autowired private WatchedItemRepository repository;
  @Autowired private TestEntityManager entityManager;

  private static WatchedItem blanket() {
    return new WatchedItem(
        StorePlatform.SHOPIFY, "example.myshopify.com", "gid://shopify/ProductVariant/1", "Blanket",
        new BigDecimal("100.00"), "https://example.com/p");
  }

  @Test
  void staleCopyCannotOverwriteANewerSave() {
    Long id = entityManager.persistAndGetId(blanket(), Long.class);
    entityManager.flush();
    entityManager.clear();

    // The price check loads its copy...
    WatchedItem staleCopy = repository.findById(id).orElseThrow();
    entityManager.detach(staleCopy);

    // ...the user changes the target in the meantime...
    WatchedItem userCopy = repository.findById(id).orElseThrow();
    userCopy.updateTargetPrice(new BigDecimal("80.00"));
    repository.saveAndFlush(userCopy);
    entityManager.clear();

    // ...so the price check's save must fail instead of reverting the target to 100.
    staleCopy.setLastPrice(new BigDecimal("90.00"));
    assertThatThrownBy(() -> repository.saveAndFlush(staleCopy))
        .isInstanceOf(ObjectOptimisticLockingFailureException.class);

    entityManager.clear();
    assertThat(repository.findById(id).orElseThrow().getTargetPrice()).isEqualByComparingTo("80.00");
  }

  @Test
  void findWithOwnerLoadsTheOwnerToo() {
    AppUser owner = entityManager.persist(
        new AppUser("google", "owner", "owner@example.com", "Owner", null, Instant.now()));
    WatchedItem item = blanket();
    item.setOwner(owner);
    Long id = entityManager.persistAndGetId(item, Long.class);
    entityManager.flush();
    entityManager.clear();

    WatchedItem loaded = repository.findWithOwnerById(id).orElseThrow();

    assertThat(Hibernate.isInitialized(loaded.getOwner())).isTrue();
  }

  @Test
  void claimGivesOnlyUnownedItemsToTheUser() {
    Instant now = Instant.parse("2026-12-20T12:00:00Z");
    AppUser admin = entityManager.persist(new AppUser("google", "1", "admin@example.com", "Admin", null, now));
    AppUser friend = entityManager.persist(new AppUser("google", "2", "friend@example.com", "Friend", null, now));
    WatchedItem friends = blanket();
    friends.setOwner(friend);
    Long friendsId = entityManager.persistAndGetId(friends, Long.class);
    Long oldId = entityManager.persistAndGetId(blanket(), Long.class);
    entityManager.flush();
    entityManager.clear();

    assertThat(repository.claimUnowned(admin)).isEqualTo(1);

    WatchedItem old = repository.findById(oldId).orElseThrow();
    assertThat(old.getOwner().getId()).isEqualTo(admin.getId());
    assertThat(repository.findById(friendsId).orElseThrow().getOwner().getId()).isEqualTo(friend.getId());
    // The claim counts as a change, so a copy loaded before it can't overwrite it.
    assertThat(old).extracting("version").isEqualTo(1L);
  }

  @Test
  void theScheduledCheckSkipsDemoItems() {
    Instant now = Instant.now();
    AppUser person = entityManager.persist(new AppUser("google", "p", "p@example.com", "P", null, now));
    AppUser demo = entityManager.persist(new AppUser(AppUser.DEMO_PROVIDER, "d", "demo@pricewatch.invalid", "D", null, now));
    WatchedItem mine = blanket();
    mine.setOwner(person);
    WatchedItem demoItem = blanket();
    demoItem.setOwner(demo);
    WatchedItem unowned = blanket();
    entityManager.persist(mine);
    entityManager.persist(demoItem);
    entityManager.persist(unowned);

    assertThat(repository.findAllToCheck()).contains(mine, unowned).doesNotContain(demoItem);
  }
}
