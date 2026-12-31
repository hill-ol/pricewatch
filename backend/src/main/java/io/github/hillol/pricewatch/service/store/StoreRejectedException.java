package io.github.hillol.pricewatch.service.store;

/**
 * The host answered, but not as a storefront API.
 * A StoreUnavailableException, so scheduled checks treat it like any other failed fetch.
 */
public class StoreRejectedException extends StoreUnavailableException {
  public StoreRejectedException(String message) {
    super(message);
  }
}