package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.WatchedItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WatchedItemRepository extends JpaRepository<WatchedItem, Long> {

  /**
   * Gives every item from before accounts to this user, and returns how many. "versioned" bumps
   * each item's version, so a copy loaded before the claim can't save over it.
   */
  @Modifying(clearAutomatically = true)
  @Query("update versioned WatchedItem i set i.owner = :owner where i.owner is null")
  int claimUnowned(AppUser owner);
}
