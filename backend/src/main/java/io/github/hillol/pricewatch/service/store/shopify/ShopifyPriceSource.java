package io.github.hillol.pricewatch.service.store.shopify;

import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.service.store.PriceFetchException;
import io.github.hillol.pricewatch.service.store.PriceSource;
import io.github.hillol.pricewatch.service.store.ResolvedProduct;
import io.github.hillol.pricewatch.service.store.StoreLink;
import io.github.hillol.pricewatch.service.store.StoreRejectedException;
import io.github.hillol.pricewatch.service.store.UnsupportedLinkException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.JsonNode;

@Component
public class ShopifyPriceSource implements PriceSource {

  private static final String VARIANT_PRICE = """
      query ($id: ID!) {
        node(id: $id) {
          ... on ProductVariant {
            price { amount }
          }
        }
      }
      """;

  // Two is enough to tell "exactly one variant" from "the user has to pick".
  private static final String PRODUCT_VARIANTS = """
      query ($handle: String!) {
        product(handle: $handle) {
          variants(first: 2) { nodes { id price { amount } } }
        }
      }
      """;

  /** Also matches /collections/x/products/y and locale prefixes like /en-ca/products/y. */
  private static final Pattern PRODUCT_PATH = Pattern.compile("/products/([^/]+)/?$");
  private static final String VARIANT_GID = "gid://shopify/ProductVariant/";

  private final ShopifyStorefrontClient storefront;

  @Autowired
  public ShopifyPriceSource(ShopifyStorefrontClient storefront) {
    this.storefront = storefront;
  }

  /** For tests, with a mock RestClient. */
  ShopifyPriceSource(RestClient restClient, String apiVersion) {
    this(new ShopifyStorefrontClient(restClient, apiVersion));
  }

  @Override
  public StorePlatform platform() {
    return StorePlatform.SHOPIFY;
  }

  @Override
  public Optional<ResolvedProduct> resolve(StoreLink link) {
    String path = link.url().getRawPath() == null ? "" : link.url().getRawPath();
    Matcher product = PRODUCT_PATH.matcher(path);
    if (!product.find()) {
      return Optional.empty();
    }
    Handle handle = new Handle(product.group(1));
    String variant = UriComponentsBuilder.fromUri(link.url()).build().getQueryParams().getFirst("variant");
    try {
      return Optional.of(variant == null
          ? onlyVariant(link.storeDomain(), handle)
          : chosenVariant(link.storeDomain(), handle, variant));
    } catch (StoreRejectedException e) {
      throw new UnsupportedLinkException(
          "isn't on a Shopify store. PriceWatch only tracks Shopify stores for now.");
    }
  }

  @Override
  public BigDecimal fetchPrice(String storeDomain, String productRef) {
    BigDecimal price = price(storeDomain, productRef);
    if (price == null) {
      throw new PriceFetchException("No price found for " + productRef + " on " + storeDomain);
    }
    return price;
  }

  private ResolvedProduct chosenVariant(String storeDomain, Handle handle, String variant) {
    if (!variant.matches("\\d+")) {
      throw new UnsupportedLinkException(
          "has a variant PriceWatch can't read. Pick the option again and copy the new URL.");
    }
    String variantId = VARIANT_GID + variant;
    BigDecimal price = price(storeDomain, variantId);
    if (price == null) {
      throw new UnsupportedLinkException(
          "points to a variant this store doesn't have. Pick the option again and copy the new URL.");
    }
    return new ResolvedProduct(
        StorePlatform.SHOPIFY, storeDomain, variantId, cleanUrl(storeDomain, handle, variantId), price);
  }

  private ResolvedProduct onlyVariant(String storeDomain, Handle handle) {
    JsonNode variants = storefront.execute(storeDomain, PRODUCT_VARIANTS, Map.of("handle", handle.decoded()))
        .path("product").path("variants").path("nodes");
    if (variants.size() == 0) {
      throw new UnsupportedLinkException("points to a product this store doesn't have.");
    }
    if (variants.size() > 1) {
      throw new UnsupportedLinkException(
          "has no variant. Pick a size or option on the product page first, then copy the URL.");
    }
    JsonNode only = variants.get(0);
    BigDecimal price = ShopifyStorefrontClient.amount(only.path("price"));
    if (price == null) {
      throw new PriceFetchException("No price found for " + handle.decoded() + " on " + storeDomain);
    }
    String variantId = only.path("id").asString();
    return new ResolvedProduct(
        StorePlatform.SHOPIFY, storeDomain, variantId, cleanUrl(storeDomain, handle, variantId), price);
  }

  private BigDecimal price(String storeDomain, String variantId) {
    return ShopifyStorefrontClient.amount(
        storefront.execute(storeDomain, VARIANT_PRICE, Map.of("id", variantId)).path("node").path("price"));
  }

  /** Every Shopify store serves /products/handle, so prefixes and tracking parameters can go. */
  private static String cleanUrl(String storeDomain, Handle handle, String variantId) {
    String variant = variantId.substring(VARIANT_GID.length());
    return "https://" + storeDomain + "/products/" + handle.raw() + "?variant=" + variant;
  }

  private record Handle(String raw) {
    String decoded() {
      return UriUtils.decode(raw, StandardCharsets.UTF_8);
    }
  }
}
