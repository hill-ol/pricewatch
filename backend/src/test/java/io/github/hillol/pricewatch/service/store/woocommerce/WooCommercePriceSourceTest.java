package io.github.hillol.pricewatch.service.store.woocommerce;

import static io.github.hillol.pricewatch.service.store.StoreTestSupport.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.service.store.ResolvedProduct;
import io.github.hillol.pricewatch.service.store.StoreLink;
import io.github.hillol.pricewatch.service.store.StoreTestSupport;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class WooCommercePriceSourceTest {

  private static final String STORE = "shop.example.com";
  private static final String PRODUCTS = "https://shop.example.com/wp-json/wc/store/v1/products";

  private static final String SIMPLE = """
      [{"id": 101, "type": "simple", "prices": {"price": "1899", "currency_minor_unit": 2}}]
      """;
  private static final String SHIRT = """
      [{"id": 200, "type": "variable", "prices": {"price": "1500", "currency_minor_unit": 2},
        "variations": [
          {"id": 201, "attributes": [{"name": "Size", "value": "small"}]},
          {"id": 202, "attributes": [{"name": "Size", "value": "large"}]}]}]
      """;
  private static final String LARGE_SHIRT = """
      {"id": 202, "type": "variation", "prices": {"price": "2499", "currency_minor_unit": 2}}
      """;

  private MockRestServiceServer server;
  private WooCommercePriceSource priceSource;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    priceSource = new WooCommercePriceSource(builder.build());
  }

  @AfterEach
  void verifyExpectedRequestsWereMade() {
    server.verify();
  }

  // --- resolve ---

  @ParameterizedTest
  @ValueSource(strings = {"/", "/shop", "/product", "/product/", "/category/bottles"})
  void pathsWithoutAProductAreNotWooCommerces(String path) {
    assertThat(priceSource.resolve(link(path))).isEmpty();
  }

  @Test
  void resolvesASimpleProductAndDropsTrackingParameters() {
    server.expect(requestTo(PRODUCTS + "?slug=bottle")).andRespond(json(SIMPLE));

    assertThat(priceSource.resolve(link("/product/bottle/?utm_source=mail")))
        .contains(product("101", "https://shop.example.com/product/bottle/", "18.99"));
  }

  @Test
  void acceptsARenamedProductBase() {
    server.expect(requestTo(PRODUCTS + "?slug=bottle")).andRespond(json(SIMPLE));

    assertThat(priceSource.resolve(link("/products/bottle"))).isPresent();
  }

  @Test
  void sendsAnEncodedSlugDecodedOnceAndKeepsItEncodedInTheLink() {
    server.expect(requestTo(PRODUCTS + "?slug=caf%C3%A9-mug")).andRespond(json(SIMPLE));

    assertThat(priceSource.resolve(link("/product/caf%C3%A9-mug/")))
        .contains(product("101", "https://shop.example.com/product/caf%C3%A9-mug/", "18.99"));
  }

  @Test
  void resolvesTheVariationMatchingTheChosenOptions() {
    server.expect(requestTo(PRODUCTS + "?slug=shirt")).andRespond(json(SHIRT));
    server.expect(requestTo(PRODUCTS + "/202")).andRespond(json(LARGE_SHIRT));

    assertThat(priceSource.resolve(link("/product/shirt/?attribute_pa_size=Large&utm_source=mail")))
        .contains(product("202", "https://shop.example.com/product/shirt/?attribute_pa_size=Large", "24.99"));
  }

  @Test
  void resolvesAVariationNamedById() {
    server.expect(requestTo(PRODUCTS + "?slug=shirt")).andRespond(json(SHIRT));
    server.expect(requestTo(PRODUCTS + "/202")).andRespond(json(LARGE_SHIRT));

    assertThat(priceSource.resolve(link("/product/shirt/?variation_id=202")))
        .contains(product("202", "https://shop.example.com/product/shirt/?variation_id=202", "24.99"));
  }

  @Test
  void aVariationThatTakesAnyValueStillFits() {
    server.expect(requestTo(PRODUCTS + "?slug=mug")).andRespond(json("""
        [{"id": 300, "type": "variable",
          "variations": [
            {"id": 301, "attributes": [{"name": "Size", "value": null}, {"name": "Color", "value": "red"}]},
            {"id": 302, "attributes": [{"name": "Size", "value": ""}, {"name": "Color", "value": "blue"}]}]}]
        """));
    server.expect(requestTo(PRODUCTS + "/302")).andRespond(json("""
        {"id": 302, "prices": {"price": "900", "currency_minor_unit": 2}}
        """));

    assertThat(priceSource.resolve(link("/product/mug/?attribute_pa_color=blue&attribute_pa_size=tall")))
        .map(ResolvedProduct::productRef)
        .contains("302");
  }

  @Test
  void asksToPickAnOptionWhenNoneIsChosen() {
    server.expect(requestTo(PRODUCTS + "?slug=shirt")).andRespond(json(SHIRT));

    assertResolveRejects("/product/shirt/", "has no option chosen");
  }

  @Test
  void rejectsAnOptionTheProductDoesNotHave() {
    server.expect(requestTo(PRODUCTS + "?slug=shirt")).andRespond(json(SHIRT));

    assertResolveRejects("/product/shirt/?attribute_pa_size=huge", "points to an option this store doesn't have");
  }

  @Test
  void rejectsAVariationIdTheProductDoesNotHave() {
    server.expect(requestTo(PRODUCTS + "?slug=shirt")).andRespond(json(SHIRT));

    assertResolveRejects("/product/shirt/?variation_id=999", "points to an option this store doesn't have");
  }

  @Test
  void rejectsAProductTheStoreDoesNotHave() {
    server.expect(requestTo(PRODUCTS + "?slug=bottle")).andRespond(json("[]"));

    assertResolveRejects("/product/bottle/", "points to a product this store doesn't have");
  }

  @Test
  void rejectsAProductWithoutASinglePrice() {
    server.expect(requestTo(PRODUCTS + "?slug=set")).andRespond(json("""
        [{"id": 400, "type": "grouped", "prices": {"price": "", "currency_minor_unit": 2}}]
        """));

    assertResolveRejects("/product/set/", "has no single price");
  }

  @Test
  void siteWithoutTheStoreApiStepsAside() {
    server.expect(requestTo(PRODUCTS + "?slug=bottle")).andRespond(withStatus(HttpStatus.NOT_FOUND));

    assertThat(priceSource.resolve(link("/product/bottle/"))).isEmpty();
  }

  @Test
  void siteAnsweringWithSomethingOtherThanAListStepsAside() {
    server.expect(requestTo(PRODUCTS + "?slug=bottle")).andRespond(json("""
        {"code": "rest_no_route"}
        """));

    assertThat(priceSource.resolve(link("/product/bottle/"))).isEmpty();
  }

  @Test
  void aBusyStoreIsNotMistakenForAnotherPlatform() {
    server.expect(requestTo(PRODUCTS + "?slug=bottle")).andRespond(withTooManyRequests());

    assertThatThrownBy(() -> priceSource.resolve(link("/product/bottle/")))
        .isExactlyInstanceOf(StoreUnavailableException.class);
  }

  // --- fetchPrice ---

  @Test
  void readsThePriceInTheCurrencysMinorUnits() {
    server.expect(requestTo(PRODUCTS + "/101")).andRespond(json("""
        {"id": 101, "prices": {"price": "1500", "currency_minor_unit": 0}}
        """));

    assertThat(priceSource.fetchPrice(STORE, "101")).isEqualByComparingTo("1500");
  }

  @Test
  void fetchFailsWithoutAPrice() {
    server.expect(requestTo(PRODUCTS + "/101")).andRespond(json("""
        {"id": 101, "prices": {}}
        """));

    assertThatThrownBy(() -> priceSource.fetchPrice(STORE, "101"))
        .isInstanceOf(StoreUnavailableException.class)
        .hasMessageContaining("101");
  }

  private static StoreLink link(String pathAndQuery) {
    return StoreTestSupport.link(STORE, pathAndQuery);
  }

  private static ResolvedProduct product(String productRef, String url, String price) {
    return new ResolvedProduct(StorePlatform.WOOCOMMERCE, STORE, productRef, url, new BigDecimal(price));
  }

  private void assertResolveRejects(String pathAndQuery, String expectedInMessage) {
    StoreTestSupport.assertRejects(priceSource, link(pathAndQuery), expectedInMessage);
  }
}
