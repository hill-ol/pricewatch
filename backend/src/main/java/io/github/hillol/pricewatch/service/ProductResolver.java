package io.github.hillol.pricewatch.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Turns a pasted product link into something a {@link PriceSource} can check. */
@Component
public class ProductResolver {

  /**
   * The server calls this host, so only a plain public hostname is allowed.
   */
  private static final Pattern PUBLIC_HOST =
      Pattern.compile("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}");

  /** The product_url column's size. */
  static final int MAX_SAVED_URL = 255;

  private final List<PriceSource> sources;

  public ProductResolver(List<PriceSource> sources) {
    this.sources = sources;
  }

  public ResolvedProduct resolve(String productUrl) {
    StoreLink link = vet(productUrl);
    for (PriceSource source : sources) {
      Optional<ResolvedProduct> product = source.resolve(link);
      if (product.isPresent()) {
        if (product.get().productUrl().length() > MAX_SAVED_URL) {
          throw new UnsupportedLinkException("is too long to save, even without its tracking parameters.");
        }
        return product.get();
      }
    }
    throw new UnsupportedLinkException(
        "isn't a product page PriceWatch can track. It works with Shopify stores for now.");
  }

  private static StoreLink vet(String productUrl) {
    URI url;
    try {
      url = new URI(productUrl);
    } catch (URISyntaxException e) {
      throw new UnsupportedLinkException("isn't a valid link.");
    }
    String host = url.getHost() == null ? "" : url.getHost().toLowerCase(Locale.ROOT);
    if (url.getUserInfo() != null || url.getPort() != -1 || !PUBLIC_HOST.matcher(host).matches()) {
      throw new UnsupportedLinkException("must be on a public store address like example.com.");
    }
    return new StoreLink(url, host);
  }
}
