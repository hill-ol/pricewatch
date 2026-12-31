package io.github.hillol.pricewatch.service.mail;

import jakarta.mail.Address;
import jakarta.mail.Flags;
import jakarta.mail.Folder;
import jakarta.mail.FolderClosedException;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.StoreClosedException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.search.AndTerm;
import jakarta.mail.search.FlagTerm;
import jakarta.mail.search.OrTerm;
import jakarta.mail.search.RecipientStringTerm;
import jakarta.mail.search.SearchTerm;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Reads unread store emails from Gmail over IMAP. Only "+pw-" mail is fetched or marked read. */
@Component
public class ImapMailboxReader implements MailboxReader {

  private static final Logger log = LoggerFactory.getLogger(ImapMailboxReader.class);

  private final String protocol;
  private final String host;
  private final int port;
  private final String username;
  private final String password;
  private final int maxPerPoll;
  private final StoreAddresses addresses;

  @Autowired
  public ImapMailboxReader(
      @Value("${pricewatch.inbox.host:imap.gmail.com}") String host,
      @Value("${pricewatch.inbox.port:993}") int port,
      @Value("${spring.mail.username:}") String username,
      @Value("${spring.mail.password:}") String password,
      @Value("${pricewatch.inbox.max-per-poll:50}") int maxPerPoll,
      StoreAddresses addresses) {
    this("imaps", host, port, username, password, maxPerPoll, addresses);
  }

  /** For tests: a reader for a local server, which uses plain "imap". */
  ImapMailboxReader(
      String protocol, String host, int port, String username, String password, int maxPerPoll,
      StoreAddresses addresses) {
    this.protocol = protocol;
    this.host = host;
    this.port = port;
    this.username = username;
    this.password = password;
    this.maxPerPoll = maxPerPoll;
    this.addresses = addresses;
  }

  @Override
  public List<IncomingMail> fetchUnread() {
    Properties props = new Properties();
    // So a stalled server can't hang the scheduler.
    props.put("mail." + protocol + ".connectiontimeout", "10000");
    props.put("mail." + protocol + ".timeout", "30000");
    Session session = Session.getInstance(props);

    try (Store store = session.getStore(protocol)) {
      store.connect(host, port, username, password);
      try (Folder inbox = store.getFolder("INBOX")) {
        inbox.open(Folder.READ_WRITE);
        SearchTerm toStore = new OrTerm(
            new RecipientStringTerm(Message.RecipientType.TO, addresses.searchTag()),
            new RecipientStringTerm(Message.RecipientType.CC, addresses.searchTag()));
        Message[] found = inbox.search(new AndTerm(new FlagTerm(new Flags(Flags.Flag.SEEN), false), toStore));

        // Oldest first, but on a backlog take the newest.
        List<Message> batch = Arrays.asList(found).subList(Math.max(0, found.length - maxPerPoll), found.length);
        List<IncomingMail> mails = new ArrayList<>();
        for (Message message : batch) {
          try {
            mails.add(read(message));
          } catch (FolderClosedException | StoreClosedException e) {
            throw e;
          } catch (MessagingException | IOException | RuntimeException e) {
            if (!inbox.isOpen()) {
              throw new MailboxException("Lost the connection to " + host + ": " + e.getMessage(), e);
            }
            // Still marked read below, so it can't block later polls.
            log.warn("Skipping store email #{} that couldn't be read: {}", message.getMessageNumber(), e.toString());
          }
          message.setFlag(Flags.Flag.SEEN, true);
        }
        return mails;
      }
    } catch (MessagingException e) {
      throw new MailboxException("Couldn't read " + host + " as " + username + ": " + e.getMessage(), e);
    }
  }

  private static IncomingMail read(Message message) throws MessagingException, IOException {
    String subject = message.getSubject() == null ? "" : message.getSubject();
    String text = MailText.text(message);
    String html = MailText.html(message);
    return new IncomingMail(
        message instanceof MimeMessage mime ? mime.getMessageID() : null,
        recipients(message),
        subject,
        text,
        MailText.confirmLink(subject, text, html),
        receivedAt(message));
  }

  private static List<String> recipients(Message message) throws MessagingException {
    List<String> recipients = new ArrayList<>();
    for (Message.RecipientType type : List.of(Message.RecipientType.TO, Message.RecipientType.CC)) {
      Address[] addresses = message.getRecipients(type);
      if (addresses != null) {
        for (Address address : addresses) {
          if (address instanceof InternetAddress internet && internet.getAddress() != null) {
            recipients.add(internet.getAddress().toLowerCase(Locale.ROOT));
          }
        }
      }
    }
    return recipients;
  }

  private static Instant receivedAt(Message message) throws MessagingException {
    Date date = message.getReceivedDate() != null ? message.getReceivedDate() : message.getSentDate();
    return date != null ? date.toInstant() : Instant.now();
  }
}