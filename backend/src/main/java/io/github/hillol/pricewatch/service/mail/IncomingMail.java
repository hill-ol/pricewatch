package io.github.hillol.pricewatch.service.mail;

import java.time.Instant;
import java.util.List;

/**
 * One email, as plain text.
 *
 * @param recipients To and Cc addresses, lower-case
 * @param confirmLink null unless it's a confirmation email
 */
public record IncomingMail(
    String messageId,
    List<String> recipients,
    String subject,
    String text,
    String confirmLink,
    Instant receivedAt) {}