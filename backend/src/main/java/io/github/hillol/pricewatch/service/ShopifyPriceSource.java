package io.github.hillol.pricewatch.service;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ShopifyPriceSource implements PriceSource {

  private static final String QUERY = """
      query ($id: ID!) {
        node(id: $id) {
          ... on ProductVariant {
            price { amount }
          }
        }
      }
      """;

  private final ShopifyStorefrontClient storefront;

  @Autowired
  public ShopifyPriceSource(ShopifyStorefrontClient storefront) {
    this.storefront = storefront;
  }

  /** For tests: a price source that sends its requests through the given RestClient. */
  ShopifyPriceSource(RestClient restClient, String apiVersion) {
    this(new ShopifyStorefrontClient(restClient, apiVersion));
  }

  @Override
  public BigDecimal fetchPrice(String storeDomain, String variantId) {
    BigDecimal price = ShopifyStorefrontClient.amount(
        storefront.execute(storeDomain, QUERY, Map.of("id", variantId)).path("node").path("price"));
    if (price == null) {
      throw new PriceFetchException("No price found for " + variantId + " on " + storeDomain);
    }
    return price;
  }
}
