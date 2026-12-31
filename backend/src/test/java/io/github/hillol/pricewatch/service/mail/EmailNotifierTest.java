package io.github.hillol.pricewatch.service.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import io.github.hillol.pricewatch.TestData;
import io.github.hillol.pricewatch.model.WatchedItem;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class EmailNotifierTest {

  private final JavaMailSender mailSender = mock(JavaMailSender.class);
  private final EmailNotifier notifier = new EmailNotifier(mailSender, "from@example.com");

  @Test
  void sendsEmailWithPriceDetails() {
    WatchedItem item = TestData.item()
        .name("Antique Ivory (Large)")
        .target("350.00")
        .url("https://example.com/products/blanket?variant=123")
        .build();

    SimpleMailMessage message = send(item, "325.00");

    assertThat(message.getFrom()).isEqualTo("from@example.com");
    assertThat(message.getTo()).containsExactly("owner@example.com");
    assertThat(message.getSubject()).isEqualTo("Price drop: Antique Ivory (Large)");
    assertThat(message.getText())
        .contains("$325.00", "$350.00", "https://example.com/products/blanket?variant=123")
        .doesNotContain("code");
  }

  @Test
  void namesTheCodeWhenTheDropComesFromIt() {
    WatchedItem item = TestData.item().target("200.00").bestCode("HOLIDAY35", "178.75").build();

    assertThat(send(item, "178.75").getText())
        .contains("$178.75 with code HOLIDAY35", "Enter HOLIDAY35 at checkout");
  }

  @Test
  void leavesOutACodeThatGivesADifferentPrice() {
    WatchedItem item = TestData.item().target("200.00").bestCode("SAVE5", "190.00").build();

    assertThat(send(item, "180.00").getText()).doesNotContain("SAVE5");
  }

  private SimpleMailMessage send(WatchedItem item, String newPrice) {
    notifier.sendPriceDrop("owner@example.com", item, new BigDecimal(newPrice));
    ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(mailSender).send(captor.capture());
    return captor.getValue();
  }
}