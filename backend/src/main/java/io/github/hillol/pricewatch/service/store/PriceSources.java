package io.github.hillol.pricewatch.service.store;

import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Every PriceSource, found by the platform it serves. */
@Component
public class PriceSources {

  private final Map<StorePlatform, PriceSource> byPlatform = new EnumMap<>(StorePlatform.class);

  public PriceSources(List<PriceSource> sources) {
    for (PriceSource source : sources) {
      if (byPlatform.put(source.platform(), source) != null) {
        throw new IllegalStateException("Two price sources for " + source.platform());
      }
    }
  }

  public PriceSource forItem(WatchedItem item) {
    PriceSource source = byPlatform.get(item.getPlatform());
    if (source == null) {
      throw new IllegalStateException("No price source for " + item.getPlatform());
    }
    return source;
  }

  /** In the enum's order, so the resolver tries platforms in a fixed order. */
  public Collection<PriceSource> all() {
    return byPlatform.values();
  }
}