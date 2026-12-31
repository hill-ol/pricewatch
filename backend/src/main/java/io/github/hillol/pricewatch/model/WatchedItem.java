package io.github.hillol.pricewatch.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.math.BigDecimal;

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

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private StorePlatform platform;

  private String storeDomain;

  /** The platform's own id for the product, such as a Shopify variant gid. */
  private String productRef;

  private String name;

  private BigDecimal targetPrice;

  /** Set by the first check and never changed, so it stays the starting point. */
  private BigDecimal firstPrice;

  private BigDecimal lastPrice;

  private boolean alerted;

  private String productUrl;

  /** The cheapest working code and its price, or null when none works. */
  private String bestCode;

  private BigDecimal bestCodePrice;

  /** A price check and a target edit can overlap, so the later save fails instead of overwriting. */
  @Version
  @Column(nullable = false)
  private long version;

  protected WatchedItem() {
    // required by JPA
  }

  public WatchedItem(
      StorePlatform platform, String storeDomain, String productRef, String name, BigDecimal targetPrice,
      String productUrl) {
    this.platform = platform;
    this.storeDomain = storeDomain;
    this.productRef = productRef;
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

  public StorePlatform getPlatform() {
    return platform;
  }

  public String getStoreDomain() {
    return storeDomain;
  }

  public String getProductRef() {
    return productRef;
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

  /** Re-arms the alert only when the price is above the new target, so an item already at target doesn't email twice. */
  public void updateTargetPrice(BigDecimal newTarget) {
    this.targetPrice = newTarget;
    BigDecimal price = getEffectivePrice();
    if (price != null && price.compareTo(newTarget) > 0) {
      this.alerted = false;
    }
  }

  public BigDecimal getFirstPrice() {
    return firstPrice;
  }

  public BigDecimal getLastPrice() {
    return lastPrice;
  }

  public void recordPrice(BigDecimal price) {
    if (firstPrice == null) {
      firstPrice = price;
    }
    lastPrice = price;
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

  /** The lower of the price and the best-code price, or null before the first check so nothing shows at target early. */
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