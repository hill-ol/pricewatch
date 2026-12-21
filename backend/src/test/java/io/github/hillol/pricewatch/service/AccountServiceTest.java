package io.github.hillol.pricewatch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.Invite;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.InviteRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.AccountService.Profile;
import io.github.hillol.pricewatch.service.SignInRefusedException.Reason;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/** Runs sign-in against a real Postgres, so invites, users and the item claim are saved for real. */
@DataJpaTest
@Import({AccountService.class, TestcontainersConfiguration.class})
@TestPropertySource(properties = "pricewatch.admin-email=Admin@Example.com")
class AccountServiceTest {

  @Autowired private AccountService accounts;
  @Autowired private AppUserRepository users;
  @Autowired private InviteRepository invites;
  @Autowired private WatchedItemRepository items;

  private AppUser admin;

  @BeforeEach
  void signInTheAdmin() {
    admin = accounts.signIn(google("admin-id", "admin@example.com"), null);
  }

  private static Profile google(String subject, String email) {
    return new Profile("google", subject, email, true, "Someone", null);
  }

  /** Saves an invite and returns its link's token. */
  private String invite(String email, Instant expiresAt) {
    String token = InviteTokens.newToken();
    invites.save(new Invite(InviteTokens.hash(token), email, admin, Instant.now(), expiresAt));
    return token;
  }

  private String invite() {
    return invite(null, Instant.now().plus(Duration.ofDays(7)));
  }

  private void assertRefused(Profile profile, String token, Reason reason) {
    assertThatThrownBy(() -> accounts.signIn(profile, token))
        .isInstanceOfSatisfying(SignInRefusedException.class, e -> assertThat(e.getReason()).isEqualTo(reason));
  }

  @Test
  void theAdminGetsInWithoutAnInviteWhateverTheEmailsCase() {
    assertThat(accounts.isAdmin(admin)).isTrue();
    assertThat(users.findByProviderAndSubject("google", "admin-id")).isPresent();
  }

  @Test
  void theAdminClaimsItemsFromBeforeAccounts() {
    WatchedItem old = items.save(new WatchedItem(
        "example.myshopify.com", "gid://shopify/ProductVariant/1", "Blanket",
        new BigDecimal("100.00"), "https://example.com/p"));

    accounts.signIn(google("admin-id", "admin@example.com"), null);

    assertThat(items.findById(old.getId()).orElseThrow().getOwner().getId()).isEqualTo(admin.getId());
  }

  @Test
  void anExistingUserGetsInAndTheirProfileIsUpdated() {
    AppUser friend = accounts.signIn(google("friend-id", "friend@example.com"), invite());

    AppUser again = accounts.signIn(new Profile("google", "friend-id", "new@example.com", true, "New name", null), null);

    assertThat(again.getId()).isEqualTo(friend.getId());
    assertThat(again.getEmail()).isEqualTo("new@example.com");
    assertThat(again.getName()).isEqualTo("New name");
    assertThat(accounts.isAdmin(again)).isFalse();
  }

  @Test
  void someoneWithoutAnInviteIsRefused() {
    assertRefused(google("stranger-id", "stranger@example.com"), null, Reason.NOT_INVITED);
    assertRefused(google("stranger-id", "stranger@example.com"), "made-up-token", Reason.NOT_INVITED);
    assertThat(users.findByProviderAndSubject("google", "stranger-id")).isEmpty();
  }

  @Test
  void anInviteLetsOnePersonIn() {
    String token = invite();

    AppUser friend = accounts.signIn(google("friend-id", "friend@example.com"), token);

    Invite used = invites.findByTokenHash(InviteTokens.hash(token)).orElseThrow();
    assertThat(used.getUsedBy()).isEqualTo(friend);
    assertRefused(google("other-id", "other@example.com"), token, Reason.INVITE_USED);
  }

  @Test
  void anExpiredInviteIsRefused() {
    String token = invite(null, Instant.now().minus(Duration.ofMinutes(1)));

    assertRefused(google("friend-id", "friend@example.com"), token, Reason.INVITE_EXPIRED);
  }

  @Test
  void anInviteForSomeoneElseIsRefused() {
    String token = invite("friend@example.com", Instant.now().plus(Duration.ofDays(7)));

    assertRefused(google("other-id", "other@example.com"), token, Reason.WRONG_ACCOUNT);
    assertThat(accounts.signIn(google("friend-id", "Friend@Example.com"), token)).isNotNull();
  }

  @Test
  void anUnverifiedEmailIsRefusedEvenForTheAdminAddress() {
    Profile unverified = new Profile("google", "impostor-id", "admin@example.com", false, "Admin", null);

    assertRefused(unverified, null, Reason.EMAIL_NOT_VERIFIED);
  }
}
