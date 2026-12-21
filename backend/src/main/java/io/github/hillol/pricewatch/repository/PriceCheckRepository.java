package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PriceCheckRepository extends JpaRepository<PriceCheck, Long> {

  void deleteByWatchedItem(WatchedItem watchedItem);

  List<PriceCheck> findByWatchedItemOrderByCheckedAtAsc(WatchedItem watchedItem);

  @Modifying
  @Query("delete from PriceCheck c where c.watchedItem in (select i from WatchedItem i where i.owner.id in :ownerIds)")
  void deleteByOwnerIds(List<Long> ownerIds);
}