package io.github.hillol.pricewatch.service;

import java.math.BigDecimal;
import java.util.Optional;

public interface PriceSource {

  /**
   * Prices a pasted link once, to prove it can be watched. Empty when the link isn't this
   * source's kind at all, so the resolver can try the next source.
   *
   * @throws UnsupportedLinkException when it is this source's kind but can't be watched
   */
  Optional<ResolvedProduct> resolve(StoreLink link);

  BigDecimal fetchPrice(String storeDomain, String productId);
}