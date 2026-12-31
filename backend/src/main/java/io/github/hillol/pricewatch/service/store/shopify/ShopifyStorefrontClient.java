package io.github.hillol.pricewatch.service.store.shopify;

import io.github.hillol.pricewatch.service.store.PriceFetchException;
import io.github.hillol.pricewatch.service.store.StoreRejectedException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.UnknownContentTypeException;
import tools.jackson.databind.JsonNode;

/**
 * The one place that talks to a store's tokenless Storefront GraphQL API: it builds the URL,
 * applies the timeouts and turns transport failures into {@link PriceFetchException}.
 * {@link ShopifyPriceSource} and {@link ShopifyCodeVerifier} only write queries and read answers.
 */
@Component
public class ShopifyStorefrontClient {

  /** Shopify API versions look like 2026-07, and "unstable" is Shopify's preview channel. */
  private static final Pattern API_VERSION = Pattern.compile("\\d{4}-\\d{2}|unstable");

  private final RestClient restClient;
  private final String apiVersion;

  @Autowired
  public ShopifyStorefrontClient(
      @Value("${pricewatch.shopify.connect-timeout:5s}") Duration connectTimeout,
      @Value("${pricewatch.shopify.read-timeout:10s}") Duration readTimeout,
      @Value("${pricewatch.shopify.api-version:2026-07}") String apiVersion) {
    this(RestClient.builder()
            .requestFactory(requestFactory(connectTimeout, readTimeout))
            .build(),
        apiVersion);
  }

  /**
   * Shopify retires each API version about a year after release, so the version is
   * configuration rather than code. A malformed value fails at startup, not on every check.
   */
  ShopifyStorefrontClient(RestClient restClient, String apiVersion) {
    if (!API_VERSION.matcher(apiVersion).matches()) {
      throw new IllegalArgumentException(
          "pricewatch.shopify.api-version must look like 2026-07, got: " + apiVersion);
    }
    this.restClient = restClient;
    this.apiVersion = apiVersion;
  }

  /**
   * Without timeouts, a store that accepts the connection but never answers would block
   * the scheduler thread forever, and no item would be checked again until a restart.
   */
  static ClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
    HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(connectTimeout)
        .build();
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
    factory.setReadTimeout(readTimeout);
    return factory;
  }

  /** Sends a query or mutation to the store and returns the response's {@code data} node. */
  JsonNode execute(String storeDomain, String document, Map<String, Object> variables) {
    Map<String, Object> body = Map.of("query", document, "variables", variables);

    JsonNode response;
    try {
      response = restClient.post()
          .uri("https://" + storeDomain + "/api/" + apiVersion + "/graphql.json")
          .contentType(MediaType.APPLICATION_JSON)
          .body(body)
          .retrieve()
          .body(JsonNode.class);
    } catch (HttpClientErrorException e) {
      if (e.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
        throw new PriceFetchException("Rate limited by " + storeDomain);
      }
      throw new StoreRejectedException(storeDomain + " has no storefront API: " + e.getStatusCode());
    } catch (UnknownContentTypeException e) {
      // Usually a 200 HTML page, which is what most non-Shopify sites send for an unknown path.
      throw new StoreRejectedException(storeDomain + " answered with " + e.getContentType() + ", not JSON");
    } catch (RestClientException e) {
      throw new PriceFetchException("Request to " + storeDomain + " failed: " + e.getMessage());
    }
    if (response == null) {
      throw new PriceFetchException("Empty response from " + storeDomain);
    }
    return response.path("data");
  }

  /** The amount of a Shopify MoneyV2 node ({@code { amount }}), or null when it's missing. */
  static BigDecimal amount(JsonNode money) {
    JsonNode amount = money.path("amount");
    return amount.isMissingNode() || amount.isNull() ? null : new BigDecimal(amount.asString());
  }
}
