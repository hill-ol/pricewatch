package io.github.hillol.pricewatch.repository;

import static io.github.hillol.pricewatch.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class AppUserRepositoryTest {

  @Autowired private AppUserRepository users;

  /** The sign-in retry in GoogleUserService relies on this, when two tabs sign in at once. */
  @Test
  void theSamePersonCannotBeAddedTwice() {
    users.saveAndFlush(new AppUser("google", "123", "me@example.com", "Me", null, NOW));

    assertThatThrownBy(() -> users.saveAndFlush(new AppUser("google", "123", "new@example.com", "Me", null, NOW)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
