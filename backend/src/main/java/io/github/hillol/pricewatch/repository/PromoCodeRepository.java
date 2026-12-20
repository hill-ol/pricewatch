package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeStatus;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCodeRepository extends JpaRepository<PromoCode, Long> {

  List<PromoCode> findByWatchedItemOrderByAddedAtAsc(WatchedItem watchedItem);

  List<PromoCode> findByWatchedItemAndStatus(WatchedItem watchedItem, PromoCodeStatus status);

  Optional<PromoCode> findByWatchedItemAndCode(WatchedItem watchedItem, String code);

  Optional<PromoCode> findByIdAndWatchedItem(Long id, WatchedItem watchedItem);

  void deleteByWatchedItem(WatchedItem watchedItem);
}