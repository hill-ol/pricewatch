package io.github.hillol.pricewatch.service.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.hillol.pricewatch.TestData;
import io.github.hillol.pricewatch.model.InboxMessage;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.InboxMessageRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.PriceCheckService;
import io.github.hillol.pricewatch.service.codes.PromoCodeService;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class InboxServiceTest {

  private static final String LOLA = "the-lola-blanket.myshopify.com";
  private static final String LOLA_ADDRESS = "you+pw-the-lola-blanket@gmail.com";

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
    return TestData.item().store(storeDomain).ref("gid://shopify/ProductVariant/" + id).name("Item " + id)
        .target("250").id(id).build();
  }

  private static IncomingMail mail(String id, String to, String subject, String text) {
    return new IncomingMail(id, List.of(to), subject, text, null, TestData.NOW);
  }

  /** A sale email to Lola's address. */
  private static IncomingMail mail(String text) {
    return mail("<id-1@example>", LOLA_ADDRESS, "Holiday sale", text);
  }

  private void receive(IncomingMail... mails) {
    when(mailbox.fetchUnread()).thenReturn(List.of(mails));
    inbox.poll();
  }

  private InboxMessage savedMessage() {
    ArgumentCaptor<InboxMessage> saved = ArgumentCaptor.forClass(InboxMessage.class);
    verify(messages).save(saved.capture());
    return saved.getValue();
  }

  @Test
  void offersCodesToItemsAtTheAddressedStoreOnly() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA), item(2, "other.myshopify.com")));
    when(promoCodes.offer(1L, "HOLIDAY35", PromoCodeSource.EMAIL)).thenReturn(true);

    receive(mail("Use code HOLIDAY35"));

    verify(promoCodes).offer(1L, "HOLIDAY35", PromoCodeSource.EMAIL);
    verify(promoCodes, never()).offer(eq(2L), anyString(), any());
    InboxMessage saved = savedMessage();
    assertThat(saved.getStoreDomain()).isEqualTo(LOLA);
    assertThat(saved.getCodesFound()).isEqualTo(1);
    verify(priceChecks).check(1L);
    verify(priceChecks, never()).check(2L);
  }

  @Test
  void findsCodesInTheSubject() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));

    receive(mail("<id-1@example>", LOLA_ADDRESS, "Use code HOLIDAY35 for 35% off", "Shop the sale"));

    verify(promoCodes).offer(1L, "HOLIDAY35", PromoCodeSource.EMAIL);
  }

  @Test
  void recordsEmailEvenWhenTheFollowUpCheckFails() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));
    when(promoCodes.offer(1L, "HOLIDAY35", PromoCodeSource.EMAIL)).thenReturn(true);
    doThrow(new StoreUnavailableException("store down")).when(priceChecks).check(1L);

    receive(mail("Use code HOLIDAY35"));

    verify(messages).save(any());
  }

  @Test
  void keepsOtherCodesWhenOneCheckFails() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));
    when(promoCodes.offer(1L, "AAA1", PromoCodeSource.EMAIL)).thenThrow(new StoreUnavailableException("store down"));
    when(promoCodes.offer(1L, "BBB2", PromoCodeSource.EMAIL)).thenReturn(true);

    receive(mail("Use code AAA1. Use code BBB2."));

    assertThat(savedMessage().getCodesFound()).isEqualTo(1);
  }

  @Test
  void oneBadEmailDoesNotStopTheRest() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));
    when(messages.save(any())).thenThrow(new IllegalStateException("db down")).thenReturn(null);

    receive(
        mail("<id-1@example>", LOLA_ADDRESS, "Sale", "Use code AAA1"),
        mail("<id-2@example>", LOLA_ADDRESS, "Sale", "Use code BBB2"));

    verify(messages, times(2)).save(any());
    verify(promoCodes).offer(1L, "BBB2", PromoCodeSource.EMAIL);
  }

  @Test
  void recordsEmailForUnknownAddressWithoutCheckingCodes() {
    when(items.findAll()).thenReturn(List.of(item(1, LOLA)));

    receive(mail("<id-1@example>", "you+pw-gone@gmail.com", "Holiday sale", "Use code HOLIDAY35"));

    verifyNoInteractions(promoCodes);
    verify(messages).save(any());
  }

  @Test
  void skipsEmailAlreadyProcessed() {
    when(messages.existsByMessageId("<id-1@example>")).thenReturn(true);

    receive(mail("Use code HOLIDAY35"));

    verifyNoInteractions(promoCodes);
    verify(messages, never()).save(any());
  }

  @Test
  void leavesEmailsUnreadWhileNothingIsWatched() {
    when(items.count()).thenReturn(0L);

    inbox.poll();

    verifyNoInteractions(mailbox);
  }

  @Test
  void survivesMailboxFailure() {
    when(mailbox.fetchUnread()).thenThrow(new MailboxException("login failed", null));

    inbox.poll();

    verifyNoInteractions(promoCodes);
  }

  @Test
  void showsTheStoreAddressAndLatestEmail() {
    when(items.findByIdAndOwnerId(1L, 7L)).thenReturn(Optional.of(item(1, LOLA)));
    when(messages.findFirstByStoreDomainOrderByReceivedAtDesc(LOLA)).thenReturn(Optional.of(new InboxMessage(
        "<id-1@example>", LOLA, "Confirm your subscription", "https://lola.example/confirm", 0, TestData.NOW)));

    assertThat(inbox.storeEmail(7, 1)).isEqualTo(new StoreEmail(
        true, LOLA_ADDRESS, TestData.NOW, "Confirm your subscription", "https://lola.example/confirm"));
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