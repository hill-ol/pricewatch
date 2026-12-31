package io.github.hillol.pricewatch.service.account;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InviteTokensTest {

  @Test
  void newTokensAreUrlSafeAndDifferent() {
    String token = InviteTokens.newToken();

    assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
    assertThat(InviteTokens.newToken()).isNotEqualTo(token);
  }

  @Test
  void theHashIsStableAndIsNotTheToken() {
    String hash = InviteTokens.hash("token");

    assertThat(hash).hasSize(64).matches("[0-9a-f]+").isEqualTo(InviteTokens.hash("token"));
    assertThat(InviteTokens.hash("token2")).isNotEqualTo(hash);
  }
}
