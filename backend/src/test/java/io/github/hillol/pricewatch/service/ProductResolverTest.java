package io.github.hillol.pricewatch.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    private final Function<StoreLink, Optional<ResolvedProduct>> answer;

    FakeSource(Function<StoreLink, Optional<ResolvedProduct>> answer) {
      this.answer = answer;
    }

    @Override
    public Optional<ResolvedProduct> resolve(StoreLink link) {
      seen.add(link);
      return answer.apply(link);
    }

    @Override
    public BigDecimal fetchPrice(String storeDomain, String productId) {
      throw new UnsupportedOperationException();
    }
  }

  private static FakeSource claiming(String productId) {
    return new FakeSource(link -> Optional.of(new ResolvedProduct(
        link.storeDomain(), productId, link.url().toString(), new BigDecimal("10.00"))));
  }

  private static FakeSource notMine() {
    return new FakeSource(link -> Optional.empty());
  }

  @Test
  void linkNoSourceClaimsSaysWhatPriceWatchCanTrack() {
    ProductResolver resolver = new ProductResolver(List.of(notMine()));

    assertThatThrownBy(() -> resolver.resolve(AMAZON_LINK))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("isn't a product page PriceWatch can track. It works with Shopify stores for now.");
  }

  @Test
  void firstSourceThatClaimsTheLinkWins() {
    FakeSource skipped = notMine();
    FakeSource first = claiming("first");
    FakeSource never = claiming("second");
    ProductResolver resolver = new ProductResolver(List.of(skipped, first, never));

    ResolvedProduct product = resolver.resolve("https://Shop.Example.com/products/blanket");

    assertThat(product.productId()).isEqualTo("first");
    assertThat(skipped.seen).hasSize(1);
    assertThat(never.seen).isEmpty();
  }

  @Test
  void rejectsAProductWhoseCleanLinkStillDoesNotFitTheColumn() {
    String tooLong = "https://example.com/products/" + "x".repeat(ProductResolver.MAX_SAVED_URL);
    FakeSource source = new FakeSource(link -> Optional.of(
        new ResolvedProduct("example.com", "x", tooLong, new BigDecimal("10.00"))));
    ProductResolver resolver = new ProductResolver(List.of(source));

    assertThatThrownBy(() -> resolver.resolve("https://example.com/products/x"))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("is too long to save, even without its tracking parameters.");
  }

  @Test
  void handsSourcesALowercaseStoreDomain() {
    FakeSource source = claiming("x");

    new ProductResolver(List.of(source)).resolve("https://Shop.Example.com/products/blanket");

    assertThat(source.seen.get(0).storeDomain()).isEqualTo("shop.example.com");
  }

  @ParameterizedTest
  @ValueSource(strings = {"example.myshopify.com", "lolablankets.com", "shop.example.co.uk"})
  void acceptsPublicStoreHostnames(String host) {
    FakeSource source = claiming("x");

    new ProductResolver(List.of(source)).resolve("https://" + host + "/products/blanket");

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
    ProductResolver resolver = new ProductResolver(List.of(source));

    assertThatThrownBy(() -> resolver.resolve(url))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("must be on a public store address like example.com.");
    assertThat(source.seen).isEmpty();
  }

  @Test
  void rejectsLinksThatAreNotValidUris() {
    ProductResolver resolver = new ProductResolver(List.of(claiming("x")));

    assertThatThrownBy(() -> resolver.resolve("https://example.com/products/a b"))
        .isInstanceOf(UnsupportedLinkException.class)
        .hasMessage("isn't a valid link.");
  }
}
