package io.github.hillol.pricewatch.service;

/** Someone already watches the most items allowed. */
public class ItemLimitException extends RuntimeException {

  public ItemLimitException(int limit) {
    super("You can watch up to " + limit + " items. Remove one to add another.");
  }
}
