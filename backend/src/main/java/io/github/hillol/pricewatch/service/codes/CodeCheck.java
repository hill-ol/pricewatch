package io.github.hillol.pricewatch.service.codes;

import io.github.hillol.pricewatch.model.PromoCodeStatus;
import java.math.BigDecimal;

/**
 * What a store said about one code on one variant.
 *
 * @param recognized false when the store says the code doesn't exist
 * @param applicable whether the store applied the code to the cart
 * @param regularPrice the variant's price before discounts
 * @param discountedPrice the variant's price after discounts
 */
public record CodeCheck(boolean recognized, boolean applicable, BigDecimal regularPrice, BigDecimal discountedPrice) {

  /** Applied but not cheaper (a free-shipping code, say) doesn't count as working for this item. */
  public PromoCodeStatus status() {
    if (!recognized) {
      return PromoCodeStatus.INVALID;
    }
    if (applicable && discountedPrice.compareTo(regularPrice) < 0) {
      return PromoCodeStatus.VALID;
    }
    return PromoCodeStatus.NOT_APPLICABLE;
  }
}