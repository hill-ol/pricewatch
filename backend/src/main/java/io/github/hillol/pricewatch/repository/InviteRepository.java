package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.Invite;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InviteRepository extends JpaRepository<Invite, Long> {

  Optional<Invite> findByTokenHash(String tokenHash);

  /** Loads who used each invite in the same query, since the list shows them. */
  @EntityGraph(attributePaths = "usedBy")
  List<Invite> findAllByOrderByCreatedAtDescIdDesc();
}
