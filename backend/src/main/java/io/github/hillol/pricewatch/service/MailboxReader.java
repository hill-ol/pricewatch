package io.github.hillol.pricewatch.service;

import java.util.List;

public interface MailboxReader {
  /** Unread store emails, marked read as fetched. Throws {@link MailboxException} if unreachable. */
  List<IncomingMail> fetchUnread();
}