package io.github.hillol.pricewatch.service.mail;

import io.github.hillol.pricewatch.model.InboxMessage;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.InboxMessageRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.ItemNotFoundException;
import io.github.hillol.pricewatch.service.PriceCheckService;
import io.github.hillol.pricewatch.service.codes.CodeExtractor;
import io.github.hillol.pricewatch.service.codes.PromoCodeService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Polls store emails and adds the codes that work to that store's items. Off without Gmail settings. */
@Service
public class InboxService {

  private static final Logger log = LoggerFactory.getLogger(InboxService.class);

  private final MailboxReader mailbox;
  private final StoreAddresses addresses;
  private final WatchedItemRepository items;
  private final InboxMessageRepository messages;
  private final PromoCodeService promoCodes;
  private final PriceCheckService priceChecks;
  private final boolean enabled;

  public InboxService(
      MailboxReader mailbox,
      StoreAddresses addresses,
      WatchedItemRepository items,
      InboxMessageRepository messages,
      PromoCodeService promoCodes,
      PriceCheckService priceChecks,
      @Value("${spring.mail.password:}") String password) {
    this.mailbox = mailbox;
    this.addresses = addresses;
    this.items = items;
    this.messages = messages;
    this.promoCodes = promoCodes;
    this.priceChecks = priceChecks;
    this.enabled = addresses.configured() && !password.isBlank();
    if (!enabled) {
      log.info("Store emails are off: set MAIL_USERNAME and MAIL_PASSWORD to turn them on");
    }
  }

  @Scheduled(initialDelayString = "PT30S", fixedDelayString = "${pricewatch.inbox.poll-interval:PT15M}")
  public void poll() {
    // Nothing watched: leave the emails unread for later.
    if (!enabled || items.count() == 0) {
      return;
    }
    List<IncomingMail> mails;
    try {
      mails = mailbox.fetchUnread();
    } catch (RuntimeException e) {
      log.warn("Couldn't read store emails, will retry next run: {}", e.getMessage());
      return;
    }
    for (IncomingMail mail : mails) {
      try {
        process(mail);
      } catch (RuntimeException e) {
        log.warn("Couldn't process email \"{}\": {}", mail.subject(), e.getMessage());
      }
    }
  }

  void process(IncomingMail mail) {
    if (mail.messageId() != null && messages.existsByMessageId(mail.messageId())) {
      return;
    }
    List<WatchedItem> watched = items.findAll();
    Set<String> storeDomains = watched.stream().map(WatchedItem::getStoreDomain).collect(Collectors.toSet());
    Optional<String> store = addresses.storeFor(mail.recipients(), storeDomains);

    int codesFound = 0;
    List<WatchedItem> gotCodes = new ArrayList<>();
    if (store.isPresent()) {
      List<String> candidates = CodeExtractor.candidates(mail.subject() + "\n" + mail.text());
      for (WatchedItem item : watched) {
        if (item.getStoreDomain().equals(store.get())) {
          int saved = offerAll(item, candidates);
          codesFound += saved;
          if (saved > 0) {
            gotCodes.add(item);
          }
        }
      }
    }
    messages.save(new InboxMessage(
        mail.messageId(), store.orElse(null), mail.subject(),
        mail.confirmLink(), codesFound, mail.receivedAt()));
    log.info("Email \"{}\" for {}: {} new code(s)", mail.subject(), store.orElse("no watched store"), codesFound);
    gotCodes.forEach(this::checkNow);
  }

  /** A new code may reach the target, so check now. */
  private void checkNow(WatchedItem item) {
    try {
      priceChecks.check(item.getId());
    } catch (RuntimeException e) {
      log.warn("Couldn't check {} after its new code, the next run will: {}", item.getName(), e.getMessage());
    }
  }

  private int offerAll(WatchedItem item, List<String> codes) {
    int saved = 0;
    for (String code : codes) {
      try {
        if (promoCodes.offer(item.getId(), code, PromoCodeSource.EMAIL)) {
          saved++;
        }
      } catch (RuntimeException e) {
        log.warn("Couldn't check code {} for item {}: {}", code, item.getId(), e.getMessage());
      }
    }
    return saved;
  }

  public StoreEmail storeEmail(long userId, long itemId) {
    WatchedItem item = items.findByIdAndOwnerId(itemId, userId).orElseThrow(() -> new ItemNotFoundException(itemId));
    if (!enabled) {
      return StoreEmail.off();
    }
    Optional<InboxMessage> latest = messages.findFirstByStoreDomainOrderByReceivedAtDesc(item.getStoreDomain());
    return new StoreEmail(
        true,
        addresses.addressFor(item.getStoreDomain()).orElse(null),
        latest.map(InboxMessage::getReceivedAt).orElse(null),
        latest.map(InboxMessage::getSubject).orElse(null),
        latest.map(InboxMessage::getConfirmLink).orElse(null));
  }
}