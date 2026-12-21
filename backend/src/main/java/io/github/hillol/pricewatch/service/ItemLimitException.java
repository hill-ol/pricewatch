package io.github.hillol.pricewatch.service;

/** Thrown when someone already watches the most items allowed. The web layer turns this into a 409. */
public class ItemLimitException extends RuntimeException {

  public ItemLimitException(int limit) {
    super("You can watch up to " + limit + " items. Remove one to add another.");
  }
}
