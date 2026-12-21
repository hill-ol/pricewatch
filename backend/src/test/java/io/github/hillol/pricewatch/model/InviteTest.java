package io.github.hillol.pricewatch.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class InviteTest {

  private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
  private static final AppUser ADMIN = new AppUser("google", "1", "admin@example.com", "Admin", null, NOW);

  private Invite invite(String email) {
    return new Invite("hash", email, ADMIN, NOW, NOW.plus(Duration.ofDays(7)));
  }

  @Test
  void isOpenUntilItExpires() {
    Invite invite = invite(null);
    assertThat(invite.isOpen(NOW.plus(Duration.ofDays(6)))).isTrue();
    assertThat(invite.isOpen(NOW.plus(Duration.ofDays(7)))).isFalse();
  }

  @Test
  void statusGoesFromOpenToExpiredOrUsed() {
    Invite invite = invite(null);
    assertThat(invite.statusAt(NOW)).isEqualTo(Invite.Status.OPEN);
    assertThat(invite.statusAt(NOW.plus(Duration.ofDays(7)))).isEqualTo(Invite.Status.EXPIRED);

    invite.useBy(new AppUser("google", "2", "friend@example.com", "Friend", null, NOW), NOW);
    assertThat(invite.statusAt(NOW.plus(Duration.ofDays(7)))).isEqualTo(Invite.Status.USED);
  }

  @Test
  void worksOnlyOnce() {
    Invite invite = invite(null);
    AppUser friend = new AppUser("google", "2", "friend@example.com", "Friend", null, NOW);

    invite.useBy(friend, NOW);

    assertThat(invite.isOpen(NOW)).isFalse();
    assertThat(invite.getUsedBy()).isSameAs(friend);
    assertThatThrownBy(() -> invite.useBy(friend, NOW)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void anInviteWithoutAnEmailAllowsAnyone() {
    assertThat(invite(null).allows("anyone@example.com")).isTrue();
  }

  @Test
  void anInviteWithAnEmailAllowsOnlyThatAccount() {
    Invite invite = invite("Friend@Example.com");
    assertThat(invite.allows("friend@example.com")).isTrue();
    assertThat(invite.allows("someone-else@example.com")).isFalse();
  }
}
