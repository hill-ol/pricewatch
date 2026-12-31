package io.github.hillol.pricewatch.service.store;

import java.net.URI;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

/** A product link whose host passed {@link ProductResolver}'s checks, so it is safe for the server to call. */
public record StoreLink(URI url, String storeDomain) {

  /** Still percent-encoded, and empty rather than null. */
  public String path() {
    return url.getRawPath() == null ? "" : url.getRawPath();
  }

  /** Values are still percent-encoded. */
  public MultiValueMap<String, String> query() {
    return UriComponentsBuilder.fromUri(url).build().getQueryParams();
  }
}
