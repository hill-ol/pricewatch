package io.github.hillol.pricewatch.service.store.shopify;

import static io.github.hillol.pricewatch.service.store.StoreTestSupport.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;

import io.github.hillol.pricewatch.service.codes.CodeCheck;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseActions;
import org.springframework.web.client.RestClient;

class ShopifyCodeVerifierTest {

  private static final String STORE = "example.myshopify.com";
  private static final String VARIANT = "gid://shopify/ProductVariant/123";
  private static final String ENDPOINT = "https://example.myshopify.com/api/2026-07/graphql.json";

  private MockRestServiceServer server;
  private ShopifyCodeVerifier verifier;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    verifier = new ShopifyCodeVerifier(builder.build(), "2026-07");
  }

  @AfterEach
  void verifyExpectedRequestsWereMade() {
    server.verify();
  }

  @Test
  void appliesTheCodeToTheVariantInANewCart() {
    expectCart()
        .andExpect(jsonPath("$.variables.input.lines[0].merchandiseId").value(VARIANT))
        .andExpect(jsonPath("$.variables.input.discountCodes[0]").value("HOLIDAY35"))
        .andRespond(json(cart("HOLIDAY35", true, "178.75", "")));

    CodeCheck check = verifier.check(STORE, VARIANT, "HOLIDAY35");

    assertThat(check.recognized()).isTrue();
    assertThat(check.applicable()).isTrue();
    assertThat(check.regularPrice()).isEqualByComparingTo("275.00");
    assertThat(check.discountedPrice()).isEqualByComparingTo("178.75");
  }

  @Test
  void matchesTheCodeIgnoringCase() {
    expectCart().andRespond(json(cart("HOLIDAY35", true, "178.75", "")));

    assertThat(verifier.check(STORE, VARIANT, "holiday35").applicable()).isTrue();
  }

  @Test
  void anUnknownCodeIsNotRecognized() {
    expectCart().andRespond(json(cart("FAKE", false, "275.00", "{\"code\": \"DISCOUNT_NOT_FOUND\"}")));

    CodeCheck check = verifier.check(STORE, VARIANT, "FAKE");

    assertThat(check.recognized()).isFalse();
    assertThat(check.applicable()).isFalse();
  }

  @Test
  void aRealCodeForOtherProductsIsRecognizedButNotApplicable() {
    expectCart().andRespond(json(cart("SHOES10", false, "275.00", "")));

    CodeCheck check = verifier.check(STORE, VARIANT, "SHOES10");

    assertThat(check.recognized()).isTrue();
    assertThat(check.applicable()).isFalse();
  }

  @Test
  void refusedCartIsAFetchFailure() {
    expectCart().andRespond(json("""
        {"data": {"cartCreate": {"cart": null, "userErrors": [{"message": "Variant is sold out"}], "warnings": []}}}
        """));

    assertThatThrownBy(() -> verifier.check(STORE, VARIANT, "HOLIDAY35"))
        .isInstanceOf(StoreUnavailableException.class)
        .hasMessageContaining("Variant is sold out");
  }

  @Test
  void cartWithoutAPriceIsAFetchFailure() {
    expectCart().andRespond(json("""
        {"data": {"cartCreate": {"cart": {"discountCodes": [], "lines": {"edges": []}}, "userErrors": [], "warnings": []}}}
        """));

    assertThatThrownBy(() -> verifier.check(STORE, VARIANT, "HOLIDAY35"))
        .isInstanceOf(StoreUnavailableException.class)
        .hasMessageContaining("No cart price");
  }

  private ResponseActions expectCart() {
    return server.expect(requestTo(ENDPOINT));
  }

  /** A cartCreate response for a $275.00 line. */
  private static String cart(String code, boolean applicable, String total, String warning) {
    return """
        {"data": {"cartCreate": {
          "cart": {
            "discountCodes": [{"code": "%s", "applicable": %b}],
            "lines": {"edges": [{"node": {"cost": {
              "subtotalAmount": {"amount": "275.0"},
              "totalAmount": {"amount": "%s"}}}}]}
          },
          "userErrors": [],
          "warnings": [%s]
        }}}
        """.formatted(code, applicable, total, warning);
  }
}
