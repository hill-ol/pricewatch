package io.github.hillol.pricewatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class InboxMessage {

  private static final int TEXT_LENGTH = 512;
  private static final int LINK_LENGTH = 2048;

  @Id
  @GeneratedValue
  private Long id;

  @Column(unique = true, length = TEXT_LENGTH)
  private String messageId;

  /** The watched store the email was addressed to, or null when none matched. */
  private String storeDomain;

  @Column(length = TEXT_LENGTH)
  private String subject;

  /** The "confirm your subscription" link, when this is a confirmation email. */
  @Column(length = LINK_LENGTH)
  private String confirmLink;

  private int codesFound;

  private Instant receivedAt;

  protected InboxMessage() {
    // required by JPA
  }

  public InboxMessage(
      String messageId,
      String storeDomain,
      String subject,
      String confirmLink,
      int codesFound,
      Instant receivedAt) {
    this.messageId = clip(messageId, TEXT_LENGTH);
    this.storeDomain = storeDomain;
    this.subject = clip(subject, TEXT_LENGTH);
    this.confirmLink = confirmLink != null && confirmLink.length() <= LINK_LENGTH ? confirmLink : null;
    this.codesFound = codesFound;
    this.receivedAt = receivedAt;
  }

  /** Long headers are cut to fit their column rather than failing the save. */
  private static String clip(String value, int max) {
    return value == null || value.length() <= max ? value : value.substring(0, max);
  }

  public Long getId() {
    return id;
  }

  public String getMessageId() {
    return messageId;
  }

  public String getStoreDomain() {
    return storeDomain;
  }

  public String getSubject() {
    return subject;
  }

  public String getConfirmLink() {
    return confirmLink;
  }

  public int getCodesFound() {
    return codesFound;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }
}