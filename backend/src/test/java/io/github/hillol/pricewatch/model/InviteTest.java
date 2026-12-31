package io.github.hillol.pricewatch.model;

import static io.github.hillol.pricewatch.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.TestData;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class InviteTest {

  private static final AppUser ADMIN = TestData.person("admin");

  private Invite invite(String email) {
    return new Invite("hash", email, ADMIN, NOW, NOW.plus(Duration.ofDays(7)));
  }

  @Test
  void statusGoesFromOpenToExpiredOrUsed() {
    Invite invite = invite(null);
    assertThat(invite.statusAt(NOW.plus(Duration.ofDays(7)).minusSeconds(1))).isEqualTo(Invite.Status.OPEN);
    assertThat(invite.statusAt(NOW.plus(Duration.ofDays(7)))).isEqualTo(Invite.Status.EXPIRED);

    invite.useBy(TestData.person("friend"), NOW);
    assertThat(invite.statusAt(NOW.plus(Duration.ofDays(7)))).isEqualTo(Invite.Status.USED);
  }

  @Test
  void worksOnlyOnce() {
    Invite invite = invite(null);
    AppUser friend = TestData.person("friend");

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
