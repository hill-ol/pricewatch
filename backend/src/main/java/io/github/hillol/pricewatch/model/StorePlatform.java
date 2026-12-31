package io.github.hillol.pricewatch.model;

// closed set of platforms
public enum StorePlatform {
  SHOPIFY(true),
  WOOCOMMERCE(false);

  private final boolean supportsCodes;

  StorePlatform(boolean supportsCodes) {
    this.supportsCodes = supportsCodes;
  }

  public boolean supportsCodes() {
    return supportsCodes;
  }
}
