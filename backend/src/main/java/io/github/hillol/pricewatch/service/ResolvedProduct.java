package io.github.hillol.pricewatch.service;

import java.math.BigDecimal;

/** A trackable product: its store, the source's id for it, a clean link and its current price. */
public record ResolvedProduct(String storeDomain, String productId, String productUrl, BigDecimal price) {}
