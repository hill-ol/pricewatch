package io.github.hillol.pricewatch.service.mail;

public class MailboxException extends RuntimeException {
  public MailboxException(String message, Throwable cause) {
    super(message, cause);
  }
}