package io.github.hillol.pricewatch.service.store;

import io.github.hillol.pricewatch.model.StorePlatform;
import java.math.BigDecimal;

/** A trackable product: its platform and store, the platform's id for it, a clean link and its current price. */
public record ResolvedProduct(
    StorePlatform platform, String storeDomain, String productRef, String productUrl, BigDecimal price) {}