package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WatchedItemRepository extends JpaRepository<WatchedItem, Long> {

  List<WatchedItem> findByOwnerId(Long ownerId, Sort sort);

  /** The item only if this person owns it, so anyone else's item looks like it doesn't exist. */
  Optional<WatchedItem> findByIdAndOwnerId(Long id, Long ownerId);

  long countByOwnerId(Long ownerId);

  /** Loads the owner in the same query, for the price check: it runs outside a transaction and needs the owner's email. */
  @EntityGraph(attributePaths = "owner")
  Optional<WatchedItem> findWithOwnerById(Long id);

  /**
   * Gives every item from before accounts to this user, and returns how many. "versioned" bumps
   * each item's version, so a copy loaded before the claim can't save over it.
   */
  @Modifying(clearAutomatically = true)
  @Query("update versioned WatchedItem i set i.owner = :owner where i.owner is null")
  int claimUnowned(AppUser owner);
}
