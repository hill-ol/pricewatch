package io.github.hillol.pricewatch.service.codes;

import io.github.hillol.pricewatch.service.store.PriceFetchException;

public interface CodeVerifier {
  /** Throws {@link PriceFetchException} when the store can't be reached or its answer can't be read. */
  CodeCheck check(String storeDomain, String productRef, String code);
}
