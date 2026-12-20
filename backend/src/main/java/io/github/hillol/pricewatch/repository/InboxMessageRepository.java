package io.github.hillol.pricewatch.repository;

import io.github.hillol.pricewatch.model.InboxMessage;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InboxMessageRepository extends JpaRepository<InboxMessage, Long> {

  boolean existsByMessageId(String messageId);

  Optional<InboxMessage> findFirstByStoreDomainOrderByReceivedAtDesc(String storeDomain);
}