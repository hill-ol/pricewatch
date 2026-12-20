package io.github.hillol.pricewatch.service;

import java.time.Instant;
import java.util.List;

/**
 * One email as read from the mailbox, already turned into plain text.
 *
 * @param recipients lower-case To and Cc addresses
 * @param confirmLink the "confirm your subscription" link, or null if this isn't a confirmation email
 */
public record IncomingMail(
    String messageId,
    List<String> recipients,
    String subject,
    String text,
    String confirmLink,
    Instant receivedAt) {}