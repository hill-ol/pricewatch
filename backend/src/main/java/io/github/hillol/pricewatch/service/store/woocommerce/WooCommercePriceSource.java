package io.github.hillol.pricewatch.service.store.woocommerce;

import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.service.store.PriceFetchException;
import io.github.hillol.pricewatch.service.store.PriceSource;
import io.github.hillol.pricewatch.service.store.ResolvedProduct;
import io.github.hillol.pricewatch.service.store.StoreHttpClient;
import io.github.hillol.pricewatch.service.store.StoreLink;
import io.github.hillol.pricewatch.service.store.StoreRejectedException;
import io.github.hillol.pricewatch.service.store.UnsupportedLinkException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.JsonNode;

/** Reads prices from WooCommerce's public Store API - needs no key */
@Component
public class WooCommercePriceSource implements PriceSource {

  private static final String PRODUCTS = "/wp-json/wc/store/v1/products";
  /** WooCommerce's default product base is /product/, and some stores rename it to /products/. */
  private static final Pattern PRODUCT_PATH = Pattern.compile("/products?/([^/]+)/?$");
  private static final String NO_SUCH_OPTION =
      "points to an option this store doesn't have. Pick the option again and copy the new URL.";

  private final StoreHttpClient http;

  @Autowired
  public WooCommercePriceSource(StoreHttpClient http) {
    this.http = http;
  }

  /** For tests, with a mock RestClient. */
  WooCommercePriceSource(RestClient restClient) {
    this(new StoreHttpClient(restClient));
  }

  @Override
  public StorePlatform platform() {
    return StorePlatform.WOOCOMMERCE;
  }

  @Override
  public Optional<ResolvedProduct> resolve(StoreLink link) {
    String path = link.url().getRawPath() == null ? "" : link.url().getRawPath();
    Matcher match = PRODUCT_PATH.matcher(path);
    if (!match.find()) {
      return Optional.empty();
    }
    String slug = UriUtils.decode(match.group(1), StandardCharsets.UTF_8);
    JsonNode products;
    try {
      products = http.get(link.storeDomain(), PRODUCTS + "?slug={slug}", slug);
    } catch (StoreRejectedException e) {
      return Optional.empty();
    }
    if (!products.isArray()) {
      return Optional.empty();
    }
    if (products.size() == 0) {
      throw new UnsupportedLinkException("points to a product this store doesn't have.");
    }

    JsonNode product = products.get(0);
    MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(link.url()).build().getQueryParams();
    String productRef;
    BigDecimal price;
    if (product.path("type").asString().equals("variable")) {
      productRef = chosenVariation(product.path("variations"), query);
      price = fetchPrice(link.storeDomain(), productRef);
    } else {
      productRef = product.path("id").asString();
      price = price(product);
    }
    if (price == null) {
      throw new UnsupportedLinkException("has no single price PriceWatch can track.");
    }
    return Optional.of(new ResolvedProduct(
        StorePlatform.WOOCOMMERCE, link.storeDomain(), productRef, cleanUrl(link, query), price));
  }

  @Override
  public BigDecimal fetchPrice(String storeDomain, String productRef) {
    BigDecimal price = price(http.get(storeDomain, PRODUCTS + "/{id}", productRef));
    if (price == null) {
      throw new PriceFetchException("No price found for " + productRef + " on " + storeDomain);
    }
    return price;
  }

  private static String chosenVariation(JsonNode variations, MultiValueMap<String, String> query) {
    String id = query.getFirst("variation_id");
    if (id != null) {
      for (JsonNode variation : variations.values()) {
        if (variation.path("id").asString().equals(id)) {
          return id;
        }
      }
      throw new UnsupportedLinkException(NO_SUCH_OPTION);
    }
    Set<String> chosen = query.entrySet().stream()
        .filter(param -> param.getKey().startsWith("attribute_"))
        .flatMap(param -> param.getValue().stream())
        .map(value -> UriUtils.decode(value, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT))
        .collect(Collectors.toSet());
    List<String> fitting = new ArrayList<>();
    for (JsonNode variation : variations.values()) {
      if (fits(variation, chosen)) {
        fitting.add(variation.path("id").asString());
      }
    }
    if (fitting.size() == 1) {
      return fitting.get(0);
    }
    if (fitting.isEmpty() && !chosen.isEmpty()) {
      throw new UnsupportedLinkException(NO_SUCH_OPTION);
    }
    throw new UnsupportedLinkException(
        "has no option chosen. Pick a size or option on the product page first, then copy the URL.");
  }

  /** A blank value means the variation takes any value for that attribute */
  private static boolean fits(JsonNode variation, Set<String> chosen) {
    for (JsonNode attribute : variation.path("attributes").values()) {
      JsonNode value = attribute.path("value");
      String wanted = value.isString() ? value.asString().toLowerCase(Locale.ROOT) : "";
      if (!wanted.isEmpty() && !chosen.contains(wanted)) {
        return false;
      }
    }
    return true;
  }

  /** Prices come in minor units */
  private static BigDecimal price(JsonNode product) {
    JsonNode prices = product.path("prices");
    JsonNode price = prices.path("price");
    if (!price.isString() || price.asString().isEmpty()) {
      return null;
    }
    return new BigDecimal(price.asString()).movePointLeft(prices.path("currency_minor_unit").asInt(2));
  }

  private static String cleanUrl(StoreLink link, MultiValueMap<String, String> query) {
    UriComponentsBuilder clean = UriComponentsBuilder.newInstance()
        .scheme("https").host(link.storeDomain()).path(link.url().getRawPath());
    query.forEach((name, values) -> {
      if (name.startsWith("attribute_") || name.equals("variation_id")) {
        clean.queryParam(name, values.toArray());
      }
    });
    return clean.build(true).toUriString();
  }
}