package io.github.hillol.pricewatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.ColumnDefault;

/** A discount code for one watched item, with what the store said the last time it was checked. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"watched_item_id", "code"}))
public class PromoCode {

  @Id
  @GeneratedValue
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "watched_item_id")
  private WatchedItem watchedItem;

  @Column(length = 64)
  private String code;

  @Enumerated(EnumType.STRING)
  private PromoCodeStatus status;

  /** This item's price with the code applied. Only set while the code is VALID. */
  private BigDecimal discountedPrice;

  /** Existing rows default to MANUAL: before email, every code was typed in. */
  @Enumerated(EnumType.STRING)
  @ColumnDefault("'MANUAL'")
  private PromoCodeSource source;

  private Instant addedAt;

  private Instant checkedAt;

  protected PromoCode() {
    // required by JPA
  }

  public PromoCode(WatchedItem watchedItem, String code, PromoCodeSource source, Instant addedAt) {
    this.watchedItem = watchedItem;
    this.code = code;
    this.source = source;
    this.addedAt = addedAt;
  }

  public void applyCheck(PromoCodeStatus found, BigDecimal priceWithCode, Instant now) {
    checkedAt = now;
    if (found == PromoCodeStatus.VALID) {
      status = PromoCodeStatus.VALID;
      discountedPrice = priceWithCode;
      return;
    }
    discountedPrice = null;
    boolean workedBefore = status == PromoCodeStatus.VALID || status == PromoCodeStatus.EXPIRED;
    status = workedBefore ? PromoCodeStatus.EXPIRED : found;
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public PromoCodeStatus getStatus() {
    return status;
  }

  public BigDecimal getDiscountedPrice() {
    return discountedPrice;
  }

  public PromoCodeSource getSource() {
    return source;
  }

  public Instant getAddedAt() {
    return addedAt;
  }

  public Instant getCheckedAt() {
    return checkedAt;
  }
}