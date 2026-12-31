package io.github.hillol.pricewatch.service.account;

/** Too many demos are running at once. */
public class DemoLimitException extends RuntimeException {

  public DemoLimitException() {
    super("Too many demos are running right now. Try again later.");
  }
}