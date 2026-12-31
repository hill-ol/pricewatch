package io.github.hillol.pricewatch.service.store;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ResponseCreator;

/** Shared helpers for tests that talk to a mock store. */
public final class StoreTestSupport {

  private StoreTestSupport() {
  }

  public static ResponseCreator json(String body) {
    return withSuccess(body, MediaType.APPLICATION_JSON);
  }

  public static StoreLink link(String storeDomain, String pathAndQuery) {
    return new StoreLink(URI.create("https://" + storeDomain + pathAndQuery), storeDomain);
  }

  public static void assertRejects(PriceSource source, StoreLink link, String expectedInMessage) {
    assertThatThrownBy(() -> source.resolve(link))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessageContaining(expectedInMessage);
  }
}
