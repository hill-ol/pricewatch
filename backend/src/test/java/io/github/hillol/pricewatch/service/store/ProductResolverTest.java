package io.github.hillol.pricewatch.service.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hillol.pricewatch.model.StorePlatform;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProductResolverTest {

  private static final String AMAZON_LINK = "https://www.amazon.com/dp/B0GZC3SKSB?th=1&psc=1";

  /** A source that answers with the given function and remembers every link it was handed. */
  private static final class FakeSource implements PriceSource {
    final List<StoreLink> seen = new ArrayList<>();
    private final StorePlatform platform;
    private final Function<StoreLink, Optional<ResolvedProduct>> answer;

    FakeSource(StorePlatform platform, Function<StoreLink, Optional<ResolvedProduct>> answer) {
      this.platform = platform;
      this.answer = answer;
    }

    @Override
    public StorePlatform platform() {
      return platform;
    }

    @Override
    public Optional<ResolvedProduct> resolve(StoreLink link) {
      seen.add(link);
      return answer.apply(link);
    }

    @Override
    public BigDecimal fetchPrice(String storeDomain, String productRef) {
      throw new UnsupportedOperationException();
    }
  }

  private static FakeSource claiming(StorePlatform platform, String productRef) {
    return new FakeSource(platform, link -> Optional.of(new ResolvedProduct(
        platform, link.storeDomain(), productRef, link.url().toString(), new BigDecimal("10.00"))));
  }

  private static FakeSource claiming(String productRef) {
    return claiming(StorePlatform.SHOPIFY, productRef);
  }

  private static FakeSource notMine(StorePlatform platform) {
    return new FakeSource(platform, link -> Optional.empty());
  }

  private static ProductResolver resolver(FakeSource... sources) {
    return new ProductResolver(new PriceSources(List.of(sources)));
  }

  @Test
  void linkNoSourceClaimsSaysWhatPriceWatchCanTrack() {
    ProductResolver resolver = resolver(notMine(StorePlatform.SHOPIFY), notMine(StorePlatform.WOOCOMMERCE));

    assertThatThrownBy(() -> resolver.resolve(AMAZON_LINK))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("isn't a product page PriceWatch can track. It works with Shopify and WooCommerce stores.");
  }

  @Test
  void theSourceThatClaimsTheLinkWins() {
    FakeSource shopify = notMine(StorePlatform.SHOPIFY);
    FakeSource woo = claiming(StorePlatform.WOOCOMMERCE, "woo");

    ResolvedProduct product = resolver(shopify, woo).resolve("https://shop.example.com/product/bottle");

    assertThat(product.productRef()).isEqualTo("woo");
    assertThat(shopify.seen).hasSize(1);
  }

  @Test
  void platformsAreTriedInEnumOrderWhateverOrderSpringListsThem() {
    FakeSource woo = claiming(StorePlatform.WOOCOMMERCE, "woo");
    FakeSource shopify = claiming(StorePlatform.SHOPIFY, "shopify");

    ResolvedProduct product = resolver(woo, shopify).resolve("https://shop.example.com/products/blanket");

    assertThat(product.productRef()).isEqualTo("shopify");
    assertThat(woo.seen).isEmpty();
  }

  @Test
  void rejectsAProductWhoseCleanLinkStillDoesNotFitTheColumn() {
    String tooLong = "https://example.com/products/" + "x".repeat(ProductResolver.MAX_SAVED_URL);
    FakeSource source = new FakeSource(StorePlatform.SHOPIFY, link -> Optional.of(new ResolvedProduct(
        StorePlatform.SHOPIFY, "example.com", "x", tooLong, new BigDecimal("10.00"))));
    ProductResolver resolver = resolver(source);

    assertThatThrownBy(() -> resolver.resolve("https://example.com/products/x"))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("is too long to save, even without its tracking parameters.");
  }

  @Test
  void handsSourcesALowercaseStoreDomain() {
    FakeSource source = claiming("x");

    resolver(source).resolve("https://Shop.Example.com/products/blanket");

    assertThat(source.seen.get(0).storeDomain()).isEqualTo("shop.example.com");
  }

  @ParameterizedTest
  @ValueSource(strings = {"example.myshopify.com", "lolablankets.com", "shop.example.co.uk"})
  void acceptsPublicStoreHostnames(String host) {
    FakeSource source = claiming("x");

    resolver(source).resolve("https://" + host + "/products/blanket");

    assertThat(source.seen).hasSize(1);
  }

  /** The server calls whatever host passes here, so none of these may reach a source. */
  @ParameterizedTest
  @ValueSource(strings = {
      "https://localhost/products/x",
      "https://127.0.0.1/products/x",
      "http://169.254.169.254/latest/meta-data",
      "https://evil.com:8080/products/x",
      "https://user@evil.com/products/x",
      "https://evil/products/x",
      "https://-bad.com/products/x"})
  void rejectsHostsThatAreNotPlainPublicHostnames(String url) {
    FakeSource source = claiming("x");
    ProductResolver resolver = resolver(source);

    assertThatThrownBy(() -> resolver.resolve(url))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("must be on a public store address like example.com.");
    assertThat(source.seen).isEmpty();
  }

  @Test
  void rejectsLinksThatAreNotValidUris() {
    ProductResolver resolver = resolver(claiming("x"));

    assertThatThrownBy(() -> resolver.resolve("https://example.com/products/a b"))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("isn't a valid link.");
  }
}
