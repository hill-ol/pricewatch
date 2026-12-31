package io.github.hillol.pricewatch.service.store;

public class StoreUnavailableException extends RuntimeException {
  public StoreUnavailableException(String message) {
    super(message);
  }
}