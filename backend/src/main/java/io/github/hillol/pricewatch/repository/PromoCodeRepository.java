package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeStatus;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PromoCodeRepository extends JpaRepository<PromoCode, Long> {

  List<PromoCode> findByWatchedItemOrderByAddedAtAsc(WatchedItem watchedItem);

  List<PromoCode> findByWatchedItemAndStatus(WatchedItem watchedItem, PromoCodeStatus status);

  Optional<PromoCode> findByWatchedItemAndCode(WatchedItem watchedItem, String code);

  Optional<PromoCode> findByIdAndWatchedItem(Long id, WatchedItem watchedItem);

  void deleteByWatchedItem(WatchedItem watchedItem);

  @Modifying
  @Query("delete from PromoCode c where c.watchedItem in (select i from WatchedItem i where i.owner.id in :ownerIds)")
  void deleteByOwnerIds(List<Long> ownerIds);

}