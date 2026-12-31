package io.github.hillol.pricewatch.service.store;

/**
 * The host answered, but not as a storefront API.
 * A PriceFetchException, so scheduled checks treat it like any other failed fetch.
 */
public class StoreRejectedException extends PriceFetchException {
  public StoreRejectedException(String message) {
    super(message);
  }
}