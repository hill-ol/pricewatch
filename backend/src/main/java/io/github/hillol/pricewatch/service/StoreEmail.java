package io.github.hillol.pricewatch.service;

import java.time.Instant;

/**
 * What the item page shows about a store's emails.
 *
 * @param enabled false when the Gmail settings are missing, so there's no address to give out
 * @param address the address to sign up with, or null when not enabled
 * @param confirmLink set while the latest email from the store asks you to confirm the subscription
 */
public record StoreEmail(
    boolean enabled,
    String address,
    Instant lastEmailAt,
    String lastSubject,
    String confirmLink) {}