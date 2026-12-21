package io.github.hillol.pricewatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

/** Someone who can sign in. Identified by their sign-in provider's id for them, not by email. */
@Entity
@Table(name = "app_user", uniqueConstraints = @UniqueConstraint(columnNames = {"provider", "subject"}))
public class AppUser {

  /** Provider of a demo account */
  public static final String DEMO_PROVIDER = "demo";

  @Id
  @GeneratedValue
  private Long id;

  /** Who vouches for this person, e.g. "google". */
  @Column(nullable = false, length = 32)
  private String provider;

  @Column(nullable = false)
  private String subject;

  @Column(nullable = false, length = 320)
  private String email;

  private String name;

  @Column(length = 2048)
  private String pictureUrl;

  @Column(nullable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private Instant lastSignInAt;

  protected AppUser() {
    // required by JPA
  }

  public AppUser(String provider, String subject, String email, String name, String pictureUrl, Instant now) {
    this.provider = provider;
    this.subject = subject;
    this.createdAt = now;
    signedIn(email, name, pictureUrl, now);
  }

  /** Records a sign-in, keeping the profile as the provider has it now. */
  public void signedIn(String email, String name, String pictureUrl, Instant now) {
    this.email = email;
    this.name = name;
    this.pictureUrl = pictureUrl;
    this.lastSignInAt = now;
  }

  public Long getId() {
    return id;
  }

  public String getProvider() {
    return provider;
  }

  public String getSubject() {
    return subject;
  }

  public String getEmail() {
    return email;
  }

  public String getName() {
    return name;
  }

  public String getPictureUrl() {
    return pictureUrl;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getLastSignInAt() {
    return lastSignInAt;
  }

  public boolean isDemo() {
    return DEMO_PROVIDER.equals(provider);
  }
}
