package io.github.hillol.pricewatch.service.store;

/**
 * The pasted link can't be watched. The message completes the sentence "Product URL ...".
 */
public class UnsupportedLinkException extends RuntimeException {
  public UnsupportedLinkException(String message) {
    super(message);
  }
}