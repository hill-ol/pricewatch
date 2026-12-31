package io.github.hillol.pricewatch.service.mail;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.hillol.pricewatch.service.codes.CodeExtractor;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class MailTextTest {

  private static final String HTML = """
      <html><head><style>.x{color:red}</style></head><body>
      <p>Use code&nbsp;<b>HOLIDAY35</b> today</p>
      <a href="https://shop.example/unsubscribe">Unsubscribe</a>
      <a href="https://shop.example/account/confirm?id=1&amp;t=2">Confirm subscription</a>
      </body></html>
      """;

  @Test
  void readsCodeThatOnlyTheHtmlVersionShows() throws Exception {
    MimeMultipart alternative = new MimeMultipart("alternative");
    MimeBodyPart plain = new MimeBodyPart();
    plain.setText("View this email in your browser.", "UTF-8");
    MimeBodyPart html = new MimeBodyPart();
    html.setContent(HTML, "text/html; charset=UTF-8");
    alternative.addBodyPart(plain);
    alternative.addBodyPart(html);
    MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
    message.setContent(alternative);
    message.saveChanges();

    assertThat(CodeExtractor.candidates(MailText.text(message))).containsExactly("HOLIDAY35");
    assertThat(MailText.html(message)).contains("HOLIDAY35");
  }

  @Test
  void readsUnknownCharsetAsUtf8() throws Exception {
    String raw = "Subject: x\r\nMIME-Version: 1.0\r\nContent-Type: text/plain; charset=x-bogus\r\n\r\nUse code BOGUS10\r\n";
    MimeMessage message = new MimeMessage(
        Session.getInstance(new Properties()), new ByteArrayInputStream(raw.getBytes(StandardCharsets.US_ASCII)));

    assertThat(MailText.text(message)).contains("Use code BOGUS10");
  }

  @Test
  void stripsHtmlToText() {
    String text = MailText.htmlToText(HTML);
    assertThat(text).contains("Use code HOLIDAY35 today").doesNotContain("color").doesNotContain("<");
  }

  @Test
  void decodesEntitiesOnceAndDropsInvisibleCharacters() {
    assertThat(MailText.htmlToText("Code:&zwnj;&#8203;FALL15 &#x2019;s &rsquo;&amp;#39;&bogus;"))
        .isEqualTo("Code:FALL15 \u2019s '&#39;&bogus;");
    assertThat(CodeExtractor.candidates(MailText.htmlToText("<p>Code:&#8239;&zwnj;FALL15</p>")))
        .containsExactly("FALL15");
  }

  @Test
  void findsConfirmLinkOnlyInConfirmationEmails() {
    String text = MailText.htmlToText(HTML);
    assertThat(MailText.confirmLink("Please confirm your subscription", text, HTML))
        .isEqualTo("https://shop.example/account/confirm?id=1&t=2");
    assertThat(MailText.confirmLink("20% off this weekend", "Use code HOLIDAY35 today", HTML)).isNull();
  }

  @Test
  void ignoresPromoFooterAndUnsubscribeLinks() {
    String promo = """
        <p>Use code SAVE20</p>
        <p>You received this email because you confirmed your subscription.</p>
        <a href="https://shop.example/unsubscribe?id=1">Unsubscribe</a>
        """;
    assertThat(MailText.confirmLink("20% off", MailText.htmlToText(promo), promo)).isNull();

    String confirm = """
        <p>Please confirm your email.</p>
        <a href="https://shop.example/subscriptions/manage">Manage subscription</a>
        <a href="https://shop.example/c?t=1">Yes, subscribe me</a>
        """;
    assertThat(MailText.confirmLink("One more step", MailText.htmlToText(confirm), confirm))
        .isEqualTo("https://shop.example/c?t=1");
  }
}
