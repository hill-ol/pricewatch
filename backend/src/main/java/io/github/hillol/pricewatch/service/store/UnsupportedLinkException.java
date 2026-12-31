package io.github.hillol.pricewatch.service.store;

/** The pasted link can't be watched. The message completes the sentence "Product URL ...". */
public class UnsupportedLinkException extends RuntimeException {

  public UnsupportedLinkException(String message) {
    super(message);
  }

  public static UnsupportedLinkException noSuchProduct() {
    return new UnsupportedLinkException("points to a product this store doesn't have.");
  }

  public static UnsupportedLinkException noSuchOption() {
    return new UnsupportedLinkException(
        "points to an option this store doesn't have. Pick the option again and copy the new URL.");
  }

  public static UnsupportedLinkException noOptionChosen() {
    return new UnsupportedLinkException(
        "has no option chosen. Pick a size or option on the product page first, then copy the URL.");
  }
}
