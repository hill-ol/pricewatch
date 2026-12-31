package io.github.hillol.pricewatch.service.mail;

import java.time.Instant;

/**
 * A store's email address and latest email, for the item page.
 *
 * @param enabled false without Gmail settings
 * @param confirmLink set while the latest email asks you to confirm
 */
public record StoreEmail(
    boolean enabled,
    String address,
    Instant lastEmailAt,
    String lastSubject,
    String confirmLink) {

  public static StoreEmail off() {
    return new StoreEmail(false, null, null, null, null);
  }
}