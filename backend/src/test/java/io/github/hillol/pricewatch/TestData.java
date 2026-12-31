package io.github.hillol.pricewatch;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.test.util.ReflectionTestUtils;

/** Valid default entities, so each test sets only the fields it checks. */
public final class TestData {

  public static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");

  private TestData() {
  }

  /** A Google user whose subject and name are {@code name}, at name@example.com. */
  public static AppUser person(String name) {
    return new AppUser("google", name, name + "@example.com", name, null, NOW);
  }

  public static AppUser demoVisitor(String name) {
    return new AppUser(AppUser.DEMO_PROVIDER, name, name + "@pricewatch.invalid", "Demo visitor", null, NOW);
  }

  /** For entities that aren't saved, since some code under test looks them up by id. */
  public static <T> T withId(T entity, long id) {
    ReflectionTestUtils.setField(entity, "id", id);
    return entity;
  }

  public static ItemBuilder item() {
    return new ItemBuilder(StorePlatform.SHOPIFY, "Blanket", "example.myshopify.com",
        "gid://shopify/ProductVariant/1", "https://example.com/products/blanket");
  }

  public static ItemBuilder wooItem() {
    return new ItemBuilder(StorePlatform.WOOCOMMERCE, "Bottle", "shop.example.com",
        "101", "https://shop.example.com/product/bottle/");
  }

  public static final class ItemBuilder {

    private final StorePlatform platform;
    private String name;
    private String storeDomain;
    private String productRef;
    private String productUrl;
    private String target = "100.00";
    private String lastPrice;
    private String bestCode;
    private String bestCodePrice;
    private AppUser owner;
    private Long id;

    private ItemBuilder(StorePlatform platform, String name, String storeDomain, String productRef, String productUrl) {
      this.platform = platform;
      this.name = name;
      this.storeDomain = storeDomain;
      this.productRef = productRef;
      this.productUrl = productUrl;
    }

    public ItemBuilder name(String name) {
      this.name = name;
      return this;
    }

    public ItemBuilder store(String storeDomain) {
      this.storeDomain = storeDomain;
      return this;
    }

    public ItemBuilder ref(String productRef) {
      this.productRef = productRef;
      return this;
    }

    public ItemBuilder url(String productUrl) {
      this.productUrl = productUrl;
      return this;
    }

    public ItemBuilder target(String target) {
      this.target = target;
      return this;
    }

    public ItemBuilder lastPrice(String lastPrice) {
      this.lastPrice = lastPrice;
      return this;
    }

    public ItemBuilder bestCode(String code, String priceWithCode) {
      this.bestCode = code;
      this.bestCodePrice = priceWithCode;
      return this;
    }

    public ItemBuilder owner(AppUser owner) {
      this.owner = owner;
      return this;
    }

    public ItemBuilder id(long id) {
      this.id = id;
      return this;
    }

    public WatchedItem build() {
      WatchedItem item = new WatchedItem(platform, storeDomain, productRef, name, new BigDecimal(target), productUrl);
      if (lastPrice != null) {
        item.setLastPrice(new BigDecimal(lastPrice));
      }
      if (bestCode != null) {
        item.setBestCode(bestCode, new BigDecimal(bestCodePrice));
      }
      if (owner != null) {
        item.setOwner(owner);
      }
      return id == null ? item : withId(item, id);
    }
  }
}
