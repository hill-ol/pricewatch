package io.github.hillol.pricewatch.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import org.hibernate.annotations.ColumnDefault;

@Entity
public class WatchedItem {

  @Id
  @GeneratedValue
  private Long id;

  /** Who added it. Null only for items from before accounts, until the admin claims them. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "owner_id")
  @JsonIgnore
  private AppUser owner;

  private String storeDomain;

  private String variantId;

  private String name;

  private BigDecimal targetPrice;

  private BigDecimal lastPrice;

  private boolean alerted;

  private String productUrl;

  /** The cheapest working discount code for this item, and the price with it. Null when none works. */
  private String bestCode;

  private BigDecimal bestCodePrice;

  /**
   * Optimistic lock: every save bumps this, and saving a copy loaded before someone else's
   * save fails instead of silently overwriting their change. The column default lets
   * Hibernate add the column to an existing database (existing rows start at 0).
   */
  @Version
  @ColumnDefault("0")
  @Column(nullable = false)
  private long version;

  protected WatchedItem() {
    // required by JPA
  }

  public WatchedItem(String storeDomain, String variantId, String name, BigDecimal targetPrice, String productUrl) {
    this.storeDomain = storeDomain;
    this.variantId = variantId;
    this.name = name;
    this.targetPrice = targetPrice;
    this.productUrl = productUrl;
  }

  public Long getId() {
    return id;
  }

  public AppUser getOwner() {
    return owner;
  }

  public void setOwner(AppUser owner) {
    this.owner = owner;
  }

  public String getStoreDomain() {
    return storeDomain;
  }

  public String getVariantId() {
    return variantId;
  }

  public String getName() {
    return name;
  }

  public BigDecimal getTargetPrice() {
    return targetPrice;
  }

  public String getProductUrl() {
    return productUrl;
  }

  public void setTargetPrice(BigDecimal targetPrice) {
    this.targetPrice = targetPrice;
  }

  /**
   * Changes the target and keeps the alert state consistent with it. If the last known
   * price is now above the new target, the alert is re-armed so the next drop to the new
   * target sends an email. Otherwise the alert state is left alone, which avoids a
   * duplicate email when the item was already alerted and is still at target.
   */
  public void updateTargetPrice(BigDecimal newTarget) {
    this.targetPrice = newTarget;
    BigDecimal price = getEffectivePrice();
    if (price != null && price.compareTo(newTarget) > 0) {
      this.alerted = false;
    }
  }

  public BigDecimal getLastPrice() {
    return lastPrice;
  }

  public void setLastPrice(BigDecimal lastPrice) {
    this.lastPrice = lastPrice;
  }

  public String getBestCode() {
    return bestCode;
  }

  public BigDecimal getBestCodePrice() {
    return bestCodePrice;
  }

  public void setBestCode(String code, BigDecimal priceWithCode) {
    this.bestCode = code;
    this.bestCodePrice = priceWithCode;
  }

  /**
   * What you'd pay right now: the price with the best code when that's lower, otherwise the
   * regular price. Alerts and the "at target" state go by this. Null before the first price
   * check, even if a code is known, so an item never shows "at target" before its price does.
   */
  public BigDecimal getEffectivePrice() {
    if (lastPrice == null) {
      return null;
    }
    if (bestCodePrice != null && bestCodePrice.compareTo(lastPrice) < 0) {
      return bestCodePrice;
    }
    return lastPrice;
  }

  public boolean isAlerted() {
    return alerted;
  }

  public void setAlerted(boolean alerted) {
    this.alerted = alerted;
  }
}