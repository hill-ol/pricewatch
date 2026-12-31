package io.github.hillol.pricewatch.service;

/** No watched item with that id, or it belongs to someone else. */
public class ItemNotFoundException extends RuntimeException {

  public ItemNotFoundException(long id) {
    super("No item with id " + id);
  }

  public ItemNotFoundException(String message) {
    super(message);
  }
}
