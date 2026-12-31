package io.github.hillol.pricewatch.service.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.hillol.pricewatch.model.InboxMessage;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.InboxMessageRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.PriceCheckService;
import io.github.hillol.pricewatch.service.codes.PromoCodeService;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class InboxServiceTest {

  private static final String LOLA = "the-lola-blanket.myshopify.com";

  private final MailboxReader mailbox = mock(MailboxReader.class);
  private final WatchedItemRepository items = mock(WatchedItemRepository.class);
  private final InboxMessageRepository messages = mock(InboxMessageRepository.class);
  private final PromoCodeService promoCodes = mock(PromoCodeService.class);
  private final PriceCheckService priceChecks = mock(PriceCheckService.class);
  private final StoreAddresses addresses = new StoreAddresses("you@gmail.com", "pw");
  private InboxService inbox;

  @BeforeEach
  void setUp() {
    inbox = new InboxService(mailbox, addresses, items, messages, promoCodes, priceChecks, "app-password");
    when(items.count()).thenReturn(1L);
  }

  private static WatchedItem item(long id, String storeDomain) {
    WatchedItem item = new WatchedItem(
        StorePlatform.SHOPIFY, storeDomain, "gid://shopify/ProductVariant/" + id, "Item " + id,
        new BigDecimal("250"), "https://" + storeDomain + "/products/x");
    ReflectionTestUtils.setField(item, "id", id);
    return item;
  }

  private static IncomingMail mail(String to, String text) {
    return new IncomingMail("<id-1@example>", List.of(to), "Holiday sale", text, null,
        Instant.parse("2026-12-20T12:00:00Z"));
  }

  @Test
  void offersCodesToItemsAtTheAddressedStoreOnly() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA), item(2, "other.myshopify.com")));
    when(promoCodes.offer(1L, "HOLIDAY35", PromoCodeSource.EMAIL)).thenReturn(true);
    when(mailbox.fetchUnread()).thenReturn(List.of(mail("you+pw-the-lola-blanket@gmail.com", "Use code HOLIDAY35")));

    inbox.poll();

    verify(promoCodes).offer(1L, "HOLIDAY35", PromoCodeSource.EMAIL);
    verify(promoCodes, never()).offer(eq(2L), anyString(), any());
    ArgumentCaptor<InboxMessage> saved = ArgumentCaptor.forClass(InboxMessage.class);
    verify(messages).save(saved.capture());
    assertThat(saved.getValue().getStoreDomain()).isEqualTo(LOLA);
    assertThat(saved.getValue().getCodesFound()).isEqualTo(1);
    verify(priceChecks).check(1L);
    verify(priceChecks, never()).check(2L);
  }

  @Test
  void recordsEmailEvenWhenTheFollowUpCheckFails() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));
    when(promoCodes.offer(1L, "HOLIDAY35", PromoCodeSource.EMAIL)).thenReturn(true);
    doThrow(new StoreUnavailableException("store down")).when(priceChecks).check(1L);
    when(mailbox.fetchUnread()).thenReturn(List.of(mail("you+pw-the-lola-blanket@gmail.com", "Use code HOLIDAY35")));

    inbox.poll();

    verify(messages).save(any());
  }

  @Test
  void leavesEmailsUnreadWhileNothingIsWatched() {
    when(items.count()).thenReturn(0L);

    inbox.poll();

    verifyNoInteractions(mailbox);
  }

  @Test
  void keepsOtherCodesWhenOneCheckFails() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));
    when(promoCodes.offer(1L, "AAA1", PromoCodeSource.EMAIL)).thenThrow(new StoreUnavailableException("store down"));
    when(promoCodes.offer(1L, "BBB2", PromoCodeSource.EMAIL)).thenReturn(true);
    when(mailbox.fetchUnread()).thenReturn(
        List.of(mail("you+pw-the-lola-blanket@gmail.com", "Use code AAA1. Use code BBB2.")));

    inbox.poll();

    ArgumentCaptor<InboxMessage> saved = ArgumentCaptor.forClass(InboxMessage.class);
    verify(messages).save(saved.capture());
    assertThat(saved.getValue().getCodesFound()).isEqualTo(1);
  }

  @Test
  void recordsEmailForUnknownAddressWithoutCheckingCodes() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));
    when(mailbox.fetchUnread()).thenReturn(List.of(mail("you+pw-gone@gmail.com", "Use code HOLIDAY35")));

    inbox.poll();

    verifyNoInteractions(promoCodes);
    verify(messages).save(any());
  }

  @Test
  void skipsEmailAlreadyProcessed() {
    when(messages.existsByMessageId("<id-1@example>")).thenReturn(true);
    when(mailbox.fetchUnread()).thenReturn(List.of(mail("you+pw-the-lola-blanket@gmail.com", "Use code HOLIDAY35")));

    inbox.poll();

    verifyNoInteractions(promoCodes);
    verify(messages, never()).save(any());
  }

  @Test
  void survivesMailboxFailure() {
    when(mailbox.fetchUnread()).thenThrow(new MailboxException("login failed", null));

    inbox.poll();

    verifyNoInteractions(promoCodes);
  }

  @Test
  void staysOffWithoutPassword() {
    InboxService off = new InboxService(mailbox, addresses, items, messages, promoCodes, priceChecks, "");
    when(items.findByIdAndOwnerId(1L, 7L)).thenReturn(Optional.of(item(1, LOLA)));

    off.poll();

    verifyNoInteractions(mailbox);
    assertThat(off.storeEmail(7, 1).enabled()).isFalse();
  }
}
