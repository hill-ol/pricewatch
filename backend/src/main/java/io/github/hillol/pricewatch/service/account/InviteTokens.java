package io.github.hillol.pricewatch.service.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Invite link tokens: random, URL-safe, and stored only as a SHA-256 hash. */
public final class InviteTokens {

  private static final SecureRandom RANDOM = new SecureRandom();

  private InviteTokens() {
  }

  /** A new token: 32 random bytes as 43 URL-safe characters, far too many to guess. */
  public static String newToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /**
   * What the database keeps in place of the token, as 64 hex characters. No salt is needed:
   * salts protect guessable secrets like passwords, and a random token isn't guessable.
   */
  public static String hash(String token) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("Every Java runtime has SHA-256", e);
    }
  }
}
