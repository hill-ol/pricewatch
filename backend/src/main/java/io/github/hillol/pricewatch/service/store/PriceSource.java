package io.github.hillol.pricewatch.service.store;

import io.github.hillol.pricewatch.model.StorePlatform;
import java.math.BigDecimal;
import java.util.Optional;

/** How one store platform reads prices. */
public interface PriceSource {

  StorePlatform platform();

  /**
   * Prices a pasted link once if it can be watched, else returns empty when the link isn't this platform's.
   *
   * @throws UnsupportedLinkException when the link is this platform's but can't be watched
   */
  Optional<ResolvedProduct> resolve(StoreLink link);

  BigDecimal fetchPrice(String storeDomain, String productRef);
}