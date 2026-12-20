package io.github.hillol.pricewatch.service;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * One address per store on your Gmail account.
 */
@Component
public class StoreAddresses {

  /** The longest part before "@" that email allows (RFC 5321); longer addresses fail at signup. */
  static final int MAX_LOCAL_PART = 64;

  private final String local;
  private final String domain;
  private final String tag;

  public StoreAddresses(
      @Value("${spring.mail.username:}") String username,
      @Value("${pricewatch.inbox.tag:pw}") String tag) {
    int at = username.indexOf('@');
    if (at > 0 && at < username.length() - 1) {
      String name = username.substring(0, at).toLowerCase(Locale.ROOT);
      int plus = name.indexOf('+');
      this.local = plus >= 0 ? name.substring(0, plus) : name;
      this.domain = username.substring(at + 1).toLowerCase(Locale.ROOT);
    } else {
      this.local = null;
      this.domain = null;
    }
    this.tag = tag.toLowerCase(Locale.ROOT);
  }

  /** False when MAIL_USERNAME isn't an email address. */
  public boolean configured() {
    return local != null;
  }

  /** The part every store address shares, e.g. "+pw-", for asking the server for only these emails. */
  public String searchTag() {
    return "+" + tag + "-";
  }

  /**
   * The store's part of the address: the host without "www.", ".myshopify.com" or the top-level
   * domain, dots turned into "-". the-lola-blanket.myshopify.com gives "the-lola-blanket", and
   * shop.foo.com and shop.bar.com stay apart as "shop-foo" and "shop-bar".
   */
  static String slug(String storeDomain) {
    String host = storeDomain.toLowerCase(Locale.ROOT)
        .replaceFirst("^www\\.", "")
        .replaceFirst("\\.myshopify\\.com$", "")
        .replaceFirst("\\.[a-z]+$", "");
    return host.replace('.', '-').replaceAll("[^a-z0-9-]", "");
  }

  public Optional<String> addressFor(String storeDomain) {
    if (!configured()) {
      return Optional.empty();
    }
    String prefix = local + searchTag();
    String slug = slug(storeDomain);
    int room = Math.max(1, MAX_LOCAL_PART - prefix.length());
    return Optional.of(prefix + slug.substring(0, Math.min(slug.length(), room)) + "@" + domain);
  }

  public Optional<String> storeFor(List<String> recipients, Collection<String> storeDomains) {
    for (String storeDomain : storeDomains) {
      Optional<String> address = addressFor(storeDomain);
      if (address.isPresent() && recipients.stream().anyMatch(address.get()::equalsIgnoreCase)) {
        return Optional.of(storeDomain);
      }
    }
    return Optional.empty();
  }
}