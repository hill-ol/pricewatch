package io.github.hillol.pricewatch.service.mail;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StoreAddressesTest {

  private final StoreAddresses addresses = new StoreAddresses("You+alerts@Gmail.com", "pw");

  @Test
  void givesEachStoreATaggedAddress() {
    assertThat(addresses.addressFor("the-lola-blanket.myshopify.com"))
        .contains("you+pw-the-lola-blanket@gmail.com");
    assertThat(addresses.addressFor("www.example.com")).contains("you+pw-example@gmail.com");
  }

  @Test
  void keepsStoresWithTheSameFirstLabelApart() {
    assertThat(addresses.addressFor("shop.foo.com")).contains("you+pw-shop-foo@gmail.com");
    assertThat(addresses.addressFor("shop.bar.com")).contains("you+pw-shop-bar@gmail.com");
    Set<String> stores = Set.of("shop.foo.com", "shop.bar.com");
    assertThat(addresses.storeFor(List.of("you+pw-shop-bar@gmail.com"), stores)).contains("shop.bar.com");
  }

  @Test
  void keepsAddressWithinEmailLengthLimit() {
    String address = addresses.addressFor(
        "the-very-long-and-detailed-name-of-a-handmade-blanket-company.myshopify.com").orElseThrow();
    assertThat(address.substring(0, address.indexOf('@'))).hasSize(StoreAddresses.MAX_LOCAL_PART);
  }

  @Test
  void matchesRecipientToWatchedStore() {
    Set<String> stores = Set.of("the-lola-blanket.myshopify.com", "other.myshopify.com");
    assertThat(addresses.storeFor(List.of("someone@else.com", "you+pw-the-lola-blanket@gmail.com"), stores))
        .contains("the-lola-blanket.myshopify.com");
    assertThat(addresses.storeFor(List.of("you+pw-unknown@gmail.com"), stores)).isEmpty();
  }

  @Test
  void isOffWithoutAnEmailUsername() {
    StoreAddresses none = new StoreAddresses("", "pw");
    assertThat(none.configured()).isFalse();
    assertThat(none.addressFor("the-lola-blanket.myshopify.com")).isEmpty();
  }
}
