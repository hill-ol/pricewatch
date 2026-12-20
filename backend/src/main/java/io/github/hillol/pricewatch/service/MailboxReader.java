package io.github.hillol.pricewatch.service;

import java.util.List;

public interface MailboxReader {
  /**
   * Unread emails sent to any store address, marked read as they are fetched so the next poll
   * skips them. Throws {@link MailboxException} when the mailbox can't be reached.
   */
  List<IncomingMail> fetchUnread();
}