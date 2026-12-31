package io.github.hillol.pricewatch.service.account;

import static io.github.hillol.pricewatch.model.StorePlatform.SHOPIFY;
import static io.github.hillol.pricewatch.model.StorePlatform.WOOCOMMERCE;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.PromoCodeStatus;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.PromoCodeRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * The sample items a demo account starts with. The products are made up, so the demo never
 * breaks when a real product sells out, and the history is dated from the moment it's created.
 */
@Component
public class DemoData {

  static final int HISTORY_DAYS = 30;

  /** The price from `daysAgo` until the next change. */
  record Change(int daysAgo, String price) {}

  record Code(String code, PromoCodeSource source, PromoCodeStatus status, String priceWithCode) {}

  record Sample(
      StorePlatform platform, String name, String store, String slug, String target, List<Change> changes, Code code) {}

  static final List<Sample> SAMPLES = List.of(
      new Sample(SHOPIFY, "Linen Throw Blanket (Oat)", "juniper-and-oak", "linen-throw", "120.00",
          List.of(new Change(30, "168.00"), new Change(20, "159.00"), new Change(9, "149.00"), new Change(2, "118.00")),
          null),
      new Sample(SHOPIFY, "Ceramic Pour-Over Set", "kiln-studio", "pour-over-set", "60.00",
          List.of(new Change(30, "78.00"), new Change(12, "72.00")),
          new Code("WELCOME15", PromoCodeSource.EMAIL, PromoCodeStatus.VALID, "61.20")),
      new Sample(SHOPIFY, "Merino Crew Sweater (Navy, M)", "fieldwork-supply", "merino-crew", "95.00",
          List.of(new Change(30, "140.00"), new Change(6, "126.00")),
          new Code("SPRING10", PromoCodeSource.MANUAL, PromoCodeStatus.INVALID, null)),
      new Sample(SHOPIFY, "Waxed Canvas Tote", "harbor-goods", "canvas-tote", "70.00",
          List.of(new Change(30, "89.00"), new Change(15, "79.00"), new Change(5, "85.00")),
          new Code("FREESHIP", PromoCodeSource.MANUAL, PromoCodeStatus.NOT_APPLICABLE, null)),
      new Sample(WOOCOMMERCE, "Insulated Water Bottle (32 oz)", "trailhead-outfitters", "water-bottle", "28.00",
          List.of(new Change(30, "34.00"), new Change(14, "32.00"), new Change(3, "29.50")),
          null));

  private final WatchedItemRepository items;
  private final PriceCheckRepository priceChecks;
  private final PromoCodeRepository codes;

  public DemoData(WatchedItemRepository items, PriceCheckRepository priceChecks, PromoCodeRepository codes) {
    this.items = items;
    this.priceChecks = priceChecks;
    this.codes = codes;
  }

  /** Call inside a transaction: the items are changed after they're saved. */
  public void addTo(AppUser user, Instant now) {
    for (Sample sample : SAMPLES) {
      add(user, sample, now);
    }
  }

  private void add(AppUser user, Sample sample, Instant now) {
    WatchedItem item = items.save(itemFor(sample));
    item.setOwner(user);

    // One check a day, at the price in effect that day.
    List<PriceCheck> checks = new ArrayList<>();
    BigDecimal price = null;
    for (int day = HISTORY_DAYS; day >= 0; day--) {
      price = priceOn(sample, day);
      checks.add(new PriceCheck(item, price, now.minus(Duration.ofDays(day))));
    }
    priceChecks.saveAll(checks);
    item.setLastPrice(price);

    Code code = sample.code();
    if (code != null) {
      BigDecimal priceWithCode = code.priceWithCode() == null ? null : new BigDecimal(code.priceWithCode());
      PromoCode promo = new PromoCode(item, code.code(), code.source(), now.minus(Duration.ofDays(3)));
      promo.applyCheck(code.status(), priceWithCode, now);
      codes.save(promo);
      if (code.status() == PromoCodeStatus.VALID) {
        item.setBestCode(code.code(), priceWithCode);
      }
    }
    item.setAlerted(item.getEffectivePrice().compareTo(item.getTargetPrice()) <= 0);
  }

  /** Mimics what each platform's resolver saves. */
  private static WatchedItem itemFor(Sample sample) {
    String site = "https://" + sample.store() + ".example";
    BigDecimal target = new BigDecimal(sample.target());
    return switch (sample.platform()) {
      case SHOPIFY -> new WatchedItem(SHOPIFY, sample.store() + ".myshopify.com",
          "gid://shopify/ProductVariant/demo-" + sample.slug(), sample.name(), target,
          site + "/products/" + sample.slug());
      case WOOCOMMERCE -> new WatchedItem(WOOCOMMERCE, sample.store() + ".example",
          "demo-" + sample.slug(), sample.name(), target,
          site + "/product/" + sample.slug() + "/");
    };
  }

  private static BigDecimal priceOn(Sample sample, int daysAgo) {
    String price = sample.changes().getFirst().price();
    for (Change change : sample.changes()) {
      if (change.daysAgo() >= daysAgo) {
        price = change.price();
      }
    }
    return new BigDecimal(price);
  }
}