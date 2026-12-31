package io.github.hillol.pricewatch.repository;

import static io.github.hillol.pricewatch.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestData;
import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.Invite;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class InviteRepositoryTest {

  @Autowired private AppUserRepository users;
  @Autowired private InviteRepository invites;
  @Autowired private TestEntityManager entityManager;

  @Test
  void twoPeopleCannotUseTheSameInvite() {
    AppUser admin = users.save(TestData.person("admin"));
    AppUser first = users.save(TestData.person("first"));
    AppUser second = users.save(TestData.person("second"));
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
