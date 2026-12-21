package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.AppUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

  Optional<AppUser> findByProviderAndSubject(String provider, String subject);
}
