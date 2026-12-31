package io.github.hillol.pricewatch.service.store.shopify;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import com.sun.net.httpserver.HttpServer;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.service.store.PriceFetchException;
import io.github.hillol.pricewatch.service.store.ResolvedProduct;
import io.github.hillol.pricewatch.service.store.StoreLink;
import io.github.hillol.pricewatch.service.store.UnsupportedLinkException;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseActions;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class ShopifyPriceSourceTest {

  private static final String STORE = "example.myshopify.com";
  private static final String VARIANT = "gid://shopify/ProductVariant/123";
  // Deliberately not the default, so the tests prove the configured version is the one used.
  private static final String API_VERSION = "2025-10";
  private static final String ENDPOINT = "https://example.myshopify.com/api/2025-10/graphql.json";
  private static final String CLEAN_URL = "https://example.myshopify.com/products/blanket?variant=123";

  private MockRestServiceServer server;
  private ShopifyPriceSource priceSource;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    priceSource = new ShopifyPriceSource(builder.build(), API_VERSION);
  }

  @AfterEach
  void verifyExpectedRequestsWereMade() {
    server.verify();
  }

  @Test
  void returnsPriceFromGraphqlResponse() {
    expectShopifyRequest()
        .andExpect(method(HttpMethod.POST))
        .andExpect(jsonPath("$.variables.id").value(VARIANT))
        .andRespond(json("""
            {"data": {"node": {"price": {"amount": "325.0"}}}}
            """));

    assertThat(priceSource.fetchPrice(STORE, VARIANT)).isEqualByComparingTo("325.00");
  }

  @Test
  void throwsWhenVariantDoesNotExist() {
    expectShopifyRequest().andRespond(json("""
        {"data": {"node": null}}
        """));

    assertFetchFailsMentioning(VARIANT);
  }

  @Test
  void throwsWhenStoreReturnsError() {
    expectShopifyRequest().andRespond(withServerError());

    assertFetchFailsMentioning(STORE);
  }

  @Test
  void wrapsTimeoutInPriceFetchException() {
    expectShopifyRequest().andRespond(withException(new SocketTimeoutException("Read timed out")));

    assertFetchFailsMentioning(STORE);
  }

  @Test
  void requestFactoryGivesUpOnServerThatNeverResponds() throws IOException {
    RestClient client = RestClient.builder()
        .requestFactory(ShopifyStorefrontClient.requestFactory(Duration.ofSeconds(1), Duration.ofMillis(200)))
        .build();

    try (HangingServer hanging = HangingServer.start()) {
      long start = System.nanoTime();

      assertThatThrownBy(() -> client.get().uri(hanging.url()).retrieve().toBodilessEntity())
          .isInstanceOf(ResourceAccessException.class);
      assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
    }
  }

  // --- resolve ---

  @ParameterizedTest
  @ValueSource(strings = {"/dp/B0GZC3SKSB", "/", "/products", "/products/", "/collections/all"})
  void pathsWithoutAProductAreNotShopifys(String path) {
    assertThat(priceSource.resolve(link(path))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "/products/blanket?variant=123",
      "/collections/sale/products/blanket?variant=123",
      "/en-ca/products/blanket/?variant=123&utm_source=x"})
  void resolvesTheChosenVariant(String pathAndQuery) {
    expectShopifyRequest()
        .andExpect(jsonPath("$.variables.id").value(VARIANT))
        .andRespond(json("""
            {"data": {"node": {"price": {"amount": "325.0"}}}}
            """));

    assertThat(priceSource.resolve(link(pathAndQuery)))
        .contains(new ResolvedProduct(StorePlatform.SHOPIFY, STORE, VARIANT, CLEAN_URL, new BigDecimal("325.0")));
  }

  @Test
  void keepsAnEncodedHandleEncodedInTheLinkButDecodedForTheApi() {
    expectShopifyRequest()
        .andExpect(jsonPath("$.variables.handle").value("café-blanket"))
        .andRespond(json("""
            {"data": {"product": {"variants": {"nodes": [
              {"id": "gid://shopify/ProductVariant/123", "price": {"amount": "99.00"}}
            ]}}}}
            """));

    assertThat(priceSource.resolve(link("/products/caf%C3%A9-blanket")))
        .map(ResolvedProduct::productUrl)
        .contains("https://" + STORE + "/products/caf%C3%A9-blanket?variant=123");
  }

  @Test
  void rejectsAVariantTheStoreDoesNotHave() {
    expectShopifyRequest().andRespond(json("""
        {"data": {"node": null}}
        """));

    assertResolveRejects("/products/blanket?variant=123", "points to a variant this store doesn't have");
  }

  @Test
  void rejectsAVariantThatIsNotANumberWithoutCallingTheStore() {
    assertResolveRejects("/products/blanket?variant=abc", "has a variant PriceWatch can't read");
  }

  @Test
  void resolvesAProductWithOnlyOneVariantWithoutAVariantInTheLink() {
    expectShopifyRequest()
        .andExpect(jsonPath("$.variables.handle").value("blanket"))
        .andRespond(json("""
            {"data": {"product": {"variants": {"nodes": [
              {"id": "gid://shopify/ProductVariant/123", "price": {"amount": "99.00"}}
            ]}}}}
            """));

    assertThat(priceSource.resolve(link("/products/blanket")))
        .contains(new ResolvedProduct(StorePlatform.SHOPIFY, STORE, VARIANT, CLEAN_URL, new BigDecimal("99.00")));
  }

  @Test
  void asksToPickAnOptionWhenTheProductHasSeveralVariants() {
    expectShopifyRequest().andRespond(json("""
        {"data": {"product": {"variants": {"nodes": [
          {"id": "gid://shopify/ProductVariant/1", "price": {"amount": "99.00"}},
          {"id": "gid://shopify/ProductVariant/2", "price": {"amount": "129.00"}}
        ]}}}}
        """));

    assertResolveRejects("/products/blanket", "has no variant. Pick a size or option");
  }

  @Test
  void rejectsAProductTheStoreDoesNotHave() {
    expectShopifyRequest().andRespond(json("""
        {"data": {"product": null}}
        """));

    assertResolveRejects("/products/blanket", "points to a product this store doesn't have");
  }

  @Test
  void hostWithoutAStorefrontApiIsNotAShopifyStore() {
    expectShopifyRequest().andRespond(withStatus(HttpStatus.NOT_FOUND));

    assertResolveRejects("/products/blanket?variant=123", "isn't on a Shopify store");
  }

  @Test
  void hostAnsweringWithHtmlIsNotAShopifyStore() {
    expectShopifyRequest().andRespond(withSuccess("<html>Not here</html>", MediaType.TEXT_HTML));

    assertResolveRejects("/products/blanket?variant=123", "isn't on a Shopify store");
  }

  @Test
  void rateLimitIsAFetchFailureNotARejection() {
    expectShopifyRequest().andRespond(withTooManyRequests());

    assertThatThrownBy(() -> priceSource.resolve(link("/products/blanket?variant=123")))
        .isExactlyInstanceOf(PriceFetchException.class);
  }

  @Test
  void timeoutIsAFetchFailureNotARejection() {
    expectShopifyRequest().andRespond(withException(new SocketTimeoutException("Read timed out")));

    assertThatThrownBy(() -> priceSource.resolve(link("/products/blanket?variant=123")))
        .isExactlyInstanceOf(PriceFetchException.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "2026-7", "latest", "2026-07/../admin"})
  void rejectsMalformedApiVersionAtStartup(String apiVersion) {
    assertThatThrownBy(() -> new ShopifyPriceSource(RestClient.create(), apiVersion))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("pricewatch.shopify.api-version");
  }

  // --- helpers ---

  private ResponseActions expectShopifyRequest() {
    return server.expect(requestTo(ENDPOINT));
  }

  private static ResponseCreator json(String body) {
    return withSuccess(body, MediaType.APPLICATION_JSON);
  }

  private static StoreLink link(String pathAndQuery) {
    return new StoreLink(URI.create("https://" + STORE + pathAndQuery), STORE);
  }

  private void assertResolveRejects(String pathAndQuery, String expectedInMessage) {
    assertThatThrownBy(() -> priceSource.resolve(link(pathAndQuery)))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessageContaining(expectedInMessage);
  }

  private void assertFetchFailsMentioning(String expectedInMessage) {
    assertThatThrownBy(() -> priceSource.fetchPrice(STORE, VARIANT))
        .isInstanceOf(PriceFetchException.class)
        .hasMessageContaining(expectedInMessage);
  }

  /** A local HTTP server that accepts every request and never answers until it is closed. */
  private static final class HangingServer implements AutoCloseable {

    private final HttpServer server;
    private final CountDownLatch release = new CountDownLatch(1);

    private HangingServer() throws IOException {
      server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
      server.createContext("/", exchange -> {
        try {
          release.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
        exchange.close();
      });
    }

    static HangingServer start() throws IOException {
      HangingServer hanging = new HangingServer();
      hanging.server.start();
      return hanging;
    }

    String url() {
      return "http://localhost:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
      release.countDown();
      server.stop(0);
    }
  }
}