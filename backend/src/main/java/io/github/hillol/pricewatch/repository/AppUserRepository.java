package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.AppUser;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

  Optional<AppUser> findByProviderAndSubject(String provider, String subject);

  long countByProviderAndCreatedAtAfter(String provider, Instant after);

  @Query("select u.id from AppUser u where u.provider = :provider and u.createdAt < :before")
  List<Long> findIdsByProviderAndCreatedAtBefore(String provider, Instant before);
}