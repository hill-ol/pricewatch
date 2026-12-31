package io.github.hillol.pricewatch.service.store;

import java.net.URI;

/** A product link whose host passed {@link ProductResolver}'s checks, so it is safe for the server to call. */
public record StoreLink(URI url, String storeDomain) {}