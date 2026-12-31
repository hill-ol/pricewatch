package io.github.hillol.pricewatch.service.store.shopify;

import io.github.hillol.pricewatch.service.store.StoreHttpClient;
import java.math.BigDecimal;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Sends Storefront GraphQL requests for {@link ShopifyPriceSource} and {@link ShopifyCodeVerifier}. */
@Component
public class ShopifyStorefrontClient {

  /** Shopify API versions look like 2026-07, and "unstable" is Shopify's preview channel. */
  private static final Pattern API_VERSION = Pattern.compile("\\d{4}-\\d{2}|unstable");

  private final StoreHttpClient http;
  private final String apiVersion;

  /** Shopify retires API versions after about a year, so the version is configured. */
  @Autowired
  public ShopifyStorefrontClient(
      StoreHttpClient http,
      @Value("${pricewatch.shopify.api-version:2026-07}") String apiVersion) {
    if (!API_VERSION.matcher(apiVersion).matches()) {
      throw new IllegalArgumentException(
          "pricewatch.shopify.api-version must look like 2026-07, got: " + apiVersion);
    }
    this.http = http;
    this.apiVersion = apiVersion;
  }

  /** For tests, with a mock RestClient. */
  ShopifyStorefrontClient(RestClient restClient, String apiVersion) {
    this(new StoreHttpClient(restClient), apiVersion);
  }

  /** Returns the response's {@code data} node. */
  JsonNode execute(String storeDomain, String document, Map<String, Object> variables) {
    Map<String, Object> body = Map.of("query", document, "variables", variables);
    return http.post(storeDomain, "/api/{version}/graphql.json", body, apiVersion).path("data");
  }

  /** The amount of a Shopify MoneyV2 node ({@code { amount }}), or null when it's missing. */
  static BigDecimal amount(JsonNode money) {
    JsonNode amount = money.path("amount");
    return amount.isMissingNode() || amount.isNull() ? null : new BigDecimal(amount.asString());
  }
}