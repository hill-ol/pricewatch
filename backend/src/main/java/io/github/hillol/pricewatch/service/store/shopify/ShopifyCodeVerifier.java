package io.github.hillol.pricewatch.service.store.shopify;

import io.github.hillol.pricewatch.service.codes.CodeCheck;
import io.github.hillol.pricewatch.service.codes.CodeVerifier;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/**
 * Puts the variant in a new cart with the code applied and reads back the price.
 * Uses the same tokenless Storefront API as {@link ShopifyPriceSource}.
 * The cart is never checked out.
 */
@Component
public class ShopifyCodeVerifier implements CodeVerifier {

  private static final String MUTATION = """
      mutation ($input: CartInput!) {
        cartCreate(input: $input) {
          cart {
            discountCodes { code applicable }
            lines(first: 1) {
              edges { node { cost { subtotalAmount { amount } totalAmount { amount } } } }
            }
          }
          userErrors { message }
          warnings { code }
        }
      }
      """;

  /** Shopify's warning for a code it doesn't know, as opposed to one that doesn't apply. */
  private static final String NOT_FOUND = "DISCOUNT_NOT_FOUND";

  private final ShopifyStorefrontClient storefront;

  @Autowired
  public ShopifyCodeVerifier(ShopifyStorefrontClient storefront) {
    this.storefront = storefront;
  }

  /** For tests: a verifier that sends its requests through the given RestClient. */
  ShopifyCodeVerifier(RestClient restClient, String apiVersion) {
    this(new ShopifyStorefrontClient(restClient, apiVersion));
  }

  @Override
  public CodeCheck check(String storeDomain, String variantId, String code) {
    Map<String, Object> input = Map.of(
        "lines", List.of(Map.of("merchandiseId", variantId, "quantity", 1)),
        "discountCodes", List.of(code));
    JsonNode result = storefront.execute(storeDomain, MUTATION, Map.of("input", input)).path("cartCreate");

    JsonNode userErrors = result.path("userErrors");
    if (userErrors.size() > 0) {
      throw new StoreUnavailableException(
          "Shopify refused the cart on " + storeDomain + ": " + userErrors.get(0).path("message").asString());
    }

    JsonNode lineCost = result.path("cart").path("lines").path("edges").path(0).path("node").path("cost");
    BigDecimal regular = ShopifyStorefrontClient.amount(lineCost.path("subtotalAmount"));
    BigDecimal discounted = ShopifyStorefrontClient.amount(lineCost.path("totalAmount"));
    if (regular == null || discounted == null) {
      throw new StoreUnavailableException("No cart price for " + variantId + " on " + storeDomain);
    }

    boolean recognized = true;
    for (JsonNode warning : result.path("warnings").values()) {
      if (NOT_FOUND.equals(warning.path("code").asString())) {
        recognized = false;
      }
    }
    boolean applicable = false;
    for (JsonNode discount : result.path("cart").path("discountCodes").values()) {
      if (code.equalsIgnoreCase(discount.path("code").asString())) {
        applicable = discount.path("applicable").asBoolean();
      }
    }
    return new CodeCheck(recognized, applicable, regular, discounted);
  }
}
