package io.github.hillol.pricewatch.service.store;

import static io.github.hillol.pricewatch.service.store.StoreTestSupport.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseActions;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

class StoreHttpClientTest {

  private static final String STORE = "shop.example.com";
  private static final String PRODUCTS = "https://shop.example.com/products";

  private MockRestServiceServer server;
  private StoreHttpClient http;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    http = new StoreHttpClient(builder.build());
  }

  @AfterEach
  void verifyExpectedRequestsWereMade() {
    server.verify();
  }

  @Test
  void getEncodesPlaceholderValues() {
    server.expect(requestTo(PRODUCTS + "?slug=a%26b%20c"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(json("[{\"id\": 7}]"));

    JsonNode products = http.get(STORE, "/products?slug={slug}", "a&b c");

    assertThat(products.get(0).path("id").asInt()).isEqualTo(7);
  }

  @Test
  void clientErrorMeansTheSiteIsNotThisKindOfStore() {
    expectGet().andRespond(withStatus(HttpStatus.NOT_FOUND));

    assertGetThrows(StoreRejectedException.class, "404");
  }

  @Test
  void htmlMeansTheSiteIsNotThisKindOfStore() {
    expectGet().andRespond(withSuccess("<html>Not here</html>", MediaType.TEXT_HTML));

    assertGetThrows(StoreRejectedException.class, "text/html");
  }

  static Stream<Named<ResponseCreator>> outages() {
    return Stream.of(
        Named.of("rate limit", withTooManyRequests()),
        Named.of("server error", withServerError()),
        Named.of("timeout", withException(new SocketTimeoutException("Read timed out"))));
  }

  @ParameterizedTest
  @MethodSource("outages")
  void outagesAreFetchFailuresNotRejections(ResponseCreator outage) {
    expectGet().andRespond(outage);

    assertGetThrows(StoreUnavailableException.class, STORE);
  }

  @Test
  void emptyBodyIsAFetchFailure() {
    expectGet().andRespond(json(""));

    assertGetThrows(StoreUnavailableException.class, "Empty response");
  }

  @Test
  void requestFactoryGivesUpOnServerThatNeverResponds() throws IOException {
    RestClient client = RestClient.builder()
        .requestFactory(StoreHttpClient.requestFactory(Duration.ofSeconds(1), Duration.ofMillis(200)))
        .build();

    try (HangingServer hanging = HangingServer.start()) {
      long start = System.nanoTime();

      assertThatThrownBy(() -> client.get().uri(hanging.url()).retrieve().toBodilessEntity())
          .isInstanceOf(ResourceAccessException.class);
      assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
    }
  }

  private ResponseActions expectGet() {
    return server.expect(requestTo(PRODUCTS));
  }

  /** Exact type, since a rejection is also a StoreUnavailableException. */
  private void assertGetThrows(Class<? extends StoreUnavailableException> type, String expectedInMessage) {
    assertThatThrownBy(() -> http.get(STORE, "/products"))
        .isExactlyInstanceOf(type)
        .hasMessageContaining(expectedInMessage);
  }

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
