package io.github.hillol.pricewatch.service.store;

import java.net.http.HttpClient;
import java.time.Duration;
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

/** Calls stores' JSON APIs, telling the wrong kind of site apart from a store that's down. */
@Component
public class StoreHttpClient {

  private final RestClient restClient;

  @Autowired
  public StoreHttpClient(
      @Value("${pricewatch.stores.connect-timeout:5s}") Duration connectTimeout,
      @Value("${pricewatch.stores.read-timeout:10s}") Duration readTimeout) {
    this(RestClient.builder()
        .requestFactory(requestFactory(connectTimeout, readTimeout))
        .build());
  }

  /** For tests, with a mock RestClient. */
  public StoreHttpClient(RestClient restClient) {
    this.restClient = restClient;
  }

  /** Without timeouts, a store that never answers would block the scheduler thread forever. */
  static ClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
    HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(connectTimeout)
        .build();
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
    factory.setReadTimeout(readTimeout);
    return factory;
  }

  /** Fills the path's {placeholders} from vars, encoded. */
  public JsonNode get(String storeDomain, String path, Object... vars) {
    return send(storeDomain, restClient.get().uri("https://" + storeDomain + path, vars));
  }

  public JsonNode post(String storeDomain, String path, Object body, Object... vars) {
    return send(storeDomain, restClient.post()
        .uri("https://" + storeDomain + path, vars)
        .contentType(MediaType.APPLICATION_JSON)
        .body(body));
  }

  private JsonNode send(String storeDomain, RestClient.RequestHeadersSpec<?> request) {
    JsonNode response;
    try {
      response = request.retrieve().body(JsonNode.class);
    } catch (HttpClientErrorException e) {
      if (e.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
        throw new StoreUnavailableException("Rate limited by " + storeDomain);
      }
      throw new StoreRejectedException(storeDomain + " rejected the request: " + e.getStatusCode());
    } catch (UnknownContentTypeException e) {
      // Usually a 200 HTML page, which is what most sites send for a path they don't have.
      throw new StoreRejectedException(storeDomain + " answered with " + e.getContentType() + ", not JSON");
    } catch (RestClientException e) {
      throw new StoreUnavailableException("Request to " + storeDomain + " failed: " + e.getMessage());
    }
    if (response == null) {
      throw new StoreUnavailableException("Empty response from " + storeDomain);
    }
    return response;
  }
}