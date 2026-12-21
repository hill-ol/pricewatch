package io.github.hillol.pricewatch.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.Invite;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class AppUserRepositoryTest {

  private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

  @Autowired private AppUserRepository users;
  @Autowired private InviteRepository invites;
  @Autowired private TestEntityManager entityManager;

  @Test
  void findsAUserByTheirProviderId() {
    users.save(new AppUser("google", "123", "me@example.com", "Me", null, NOW));

    assertThat(users.findByProviderAndSubject("google", "123")).get()
        .extracting(AppUser::getEmail).isEqualTo("me@example.com");
    assertThat(users.findByProviderAndSubject("google", "456")).isEmpty();
  }

  @Test
  void theSamePersonCannotBeAddedTwice() {
    users.saveAndFlush(new AppUser("google", "123", "me@example.com", "Me", null, NOW));

    assertThatThrownBy(() -> users.saveAndFlush(new AppUser("google", "123", "new@example.com", "Me", null, NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void findsAnInviteByItsTokenHash() {
    AppUser admin = users.save(new AppUser("google", "1", "admin@example.com", "Admin", null, NOW));
    invites.saveAndFlush(new Invite("a".repeat(64), null, admin, NOW, NOW.plus(Duration.ofDays(7))));

    assertThat(invites.findByTokenHash("a".repeat(64))).get()
        .extracting(Invite::getCreatedBy).isEqualTo(admin);
    assertThat(invites.findByTokenHash("b".repeat(64))).isEmpty();
  }

  @Test
  void twoPeopleCannotUseTheSameInvite() {
    AppUser admin = users.save(new AppUser("google", "1", "admin@example.com", "Admin", null, NOW));
    AppUser first = users.save(new AppUser("google", "2", "first@example.com", "First", null, NOW));
    AppUser second = users.save(new AppUser("google", "3", "second@example.com", "Second", null, NOW));
    Long id = invites.saveAndFlush(new Invite("a".repeat(64), null, admin, NOW, NOW.plus(Duration.ofDays(7)))).getId();
    entityManager.clear();

    // Both open the link at the same moment, so both see it unused...
    Invite secondCopy = invites.findById(id).orElseThrow();
    entityManager.detach(secondCopy);
    Invite firstCopy = invites.findById(id).orElseThrow();

    firstCopy.useBy(first, NOW);
    invites.saveAndFlush(firstCopy);
    entityManager.clear();

    // ...but only the first one gets in.
    secondCopy.useBy(second, NOW);
    assertThatThrownBy(() -> invites.saveAndFlush(secondCopy))
        .isInstanceOf(ObjectOptimisticLockingFailureException.class);
  }
}
