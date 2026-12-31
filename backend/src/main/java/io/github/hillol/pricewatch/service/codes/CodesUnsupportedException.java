package io.github.hillol.pricewatch.service.codes;

public class CodesUnsupportedException extends RuntimeException {
  public CodesUnsupportedException() {
    super("Discount codes work only on Shopify stores.");
  }
}
