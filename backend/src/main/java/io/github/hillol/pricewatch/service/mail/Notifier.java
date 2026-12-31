package io.github.hillol.pricewatch.service.mail;

import io.github.hillol.pricewatch.model.WatchedItem;
import java.math.BigDecimal;

public interface Notifier {
  void sendPriceDrop(String to, WatchedItem item, BigDecimal newPrice);
}