package io.github.hillol.pricewatch.service.mail;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.store.StoredMessage;
import com.icegreen.greenmail.user.GreenMailUser;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.Flags;
import jakarta.mail.Message.RecipientType;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class ImapMailboxReaderTest {

  private static final String ME = "you@gmail.com";
  private static final String LOLA_ADDRESS = "you+pw-the-lola-blanket@gmail.com";

  @RegisterExtension
  static final GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.IMAP);

  private GreenMailUser user;

  @BeforeEach
  void setUp() {
    user = greenMail.setUser(ME, ME, "secret");
  }

  @Test
  void fetchesOnlyStoreMailAndMarksItRead() throws Exception {
    deliver(message(RecipientType.TO, LOLA_ADDRESS, "Lola sale"));
    deliver(message(RecipientType.TO, ME, "Dinner on Friday?"));
    deliver(message(RecipientType.CC, "You+PW-The-Lola-Blanket@gmail.com", "Copied sale"));

    List<IncomingMail> mails = reader(50).fetchUnread();

    assertThat(mails).extracting(IncomingMail::subject).containsExactly("Lola sale", "Copied sale");
    assertThat(mails.get(1).recipients()).contains(LOLA_ADDRESS);
    assertThat(mails.get(0).text()).contains("Use code HOLIDAY35");
    assertThat(unreadSubjects()).containsExactly("Dinner on Friday?");
    assertThat(reader(50).fetchUnread()).isEmpty();
  }

  @Test
  void takesTheNewestOnABacklog() throws Exception {
    for (String subject : List.of("Oldest", "Middle", "Newest")) {
      deliver(message(RecipientType.TO, LOLA_ADDRESS, subject));
    }

    assertThat(reader(2).fetchUnread()).extracting(IncomingMail::subject).containsExactly("Middle", "Newest");
    assertThat(unreadSubjects()).containsExactly("Oldest");
  }

  @Test
  void marksAnUnreadableEmailReadSoItCannotBlockLaterPolls() throws Exception {
    // One base64 character can't be decoded, so reading the body fails.
    deliver(raw("""
        To: %s
        Subject: Broken
        MIME-Version: 1.0
        Content-Type: text/plain; charset=UTF-8
        Content-Transfer-Encoding: base64

        Q
        """.formatted(LOLA_ADDRESS)));
    deliver(message(RecipientType.TO, LOLA_ADDRESS, "Lola sale"));

    assertThat(reader(50).fetchUnread()).extracting(IncomingMail::subject).containsExactly("Lola sale");
    assertThat(unreadSubjects()).isEmpty();
  }

  private static ImapMailboxReader reader(int maxPerPoll) {
    return new ImapMailboxReader("imap", "127.0.0.1", greenMail.getImap().getPort(), ME, "secret", maxPerPoll,
        new StoreAddresses(ME, "pw"));
  }

  private static MimeMessage message(RecipientType type, String to, String subject) throws Exception {
    MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
    message.setFrom("shop@example.com");
    message.setRecipients(RecipientType.TO, ME);
    message.setRecipients(type, to);
    message.setSubject(subject);
    message.setText("Use code HOLIDAY35 today");
    return message;
  }

  private static MimeMessage raw(String source) throws Exception {
    byte[] bytes = source.replace("\n", "\r\n").getBytes(StandardCharsets.US_ASCII);
    return new MimeMessage(Session.getInstance(new Properties()), new ByteArrayInputStream(bytes));
  }

  private void deliver(MimeMessage message) {
    user.deliver(message);
  }

  private List<String> unreadSubjects() throws Exception {
    return greenMail.getManagers().getImapHostManager().getInbox(user).getMessages().stream()
        .filter(stored -> !stored.getFlags().contains(Flags.Flag.SEEN))
        .map(ImapMailboxReaderTest::subject)
        .toList();
  }

  private static String subject(StoredMessage stored) {
    try {
      return stored.getMimeMessage().getSubject();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
