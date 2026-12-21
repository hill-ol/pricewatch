package io.github.hillol.pricewatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.time.Instant;

/** A single-use invite link. Only a hash of the link's token is stored. */
@Entity
public class Invite {

  @Id
  @GeneratedValue
  private Long id;

  @Column(nullable = false, unique = true, length = 64)
  private String tokenHash;

  /** When set, only this Google account can use the invite. */
  @Column(length = 320)
  private String email;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "created_by")
  private AppUser createdBy;

  @Column(nullable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private Instant expiresAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "used_by")
  private AppUser usedBy;

  private Instant usedAt;

  /** Optimistic lock: if two people open the same link at once, only the first can use it. */
  @Version
  private long version;

  protected Invite() {
    // required by JPA
  }

  public Invite(String tokenHash, String email, AppUser createdBy, Instant createdAt, Instant expiresAt) {
    this.tokenHash = tokenHash;
    this.email = email;
    this.createdBy = createdBy;
    this.createdAt = createdAt;
    this.expiresAt = expiresAt;
  }

  public enum Status { OPEN, USED, EXPIRED }

  public Status statusAt(Instant now) {
    if (usedBy != null) {
      return Status.USED;
    }
    return now.isBefore(expiresAt) ? Status.OPEN : Status.EXPIRED;
  }

  /** Whether it can still let someone in: not used yet and not expired. */
  public boolean isOpen(Instant now) {
    return statusAt(now) == Status.OPEN;
  }

  /** Whether this account may use it: any account, unless the invite names one. */
  public boolean allows(String email) {
    return this.email == null || this.email.equalsIgnoreCase(email);
  }

  public void useBy(AppUser user, Instant now) {
    if (!isOpen(now)) {
      throw new IllegalStateException("Invite " + id + " is used or expired");
    }
    this.usedBy = user;
    this.usedAt = now;
  }

  public Long getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public AppUser getCreatedBy() {
    return createdBy;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public AppUser getUsedBy() {
    return usedBy;
  }

  public Instant getUsedAt() {
    return usedAt;
  }
}
