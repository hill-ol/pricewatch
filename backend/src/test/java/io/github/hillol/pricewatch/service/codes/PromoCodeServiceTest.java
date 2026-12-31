package io.github.hillol.pricewatch.service.codes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.PromoCodeRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.ItemNotFoundException;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class PromoCodeServiceTest {

  private static final String STORE = "the-lola-blanket.myshopify.com";
  private static final String VARIANT = "gid://shopify/ProductVariant/1";

  private final WatchedItemRepository items = mock(WatchedItemRepository.class);
  private final PromoCodeRepository codes = mock(PromoCodeRepository.class);
  private final CodeVerifier verifier = mock(CodeVerifier.class);
  private final PromoCodeService service = new PromoCodeService(items, codes, verifier);

  @BeforeEach
  void setUp() {
    WatchedItem item = new WatchedItem(
        StorePlatform.SHOPIFY, STORE, VARIANT, "Blanket", new BigDecimal("200"), "https://x/products/b");
    ReflectionTestUtils.setField(item, "id", 1L);
    when(items.findById(1L)).thenReturn(Optional.of(item));
    when(codes.findByWatchedItemAndCode(any(), any())).thenReturn(Optional.empty());
  }

  private static WatchedItem wooItem() {
    WatchedItem item = new WatchedItem(
        StorePlatform.WOOCOMMERCE, "shop.example.com", "101", "Bottle", new BigDecimal("20"),
        "https://shop.example.com/product/bottle/");
    ReflectionTestUtils.setField(item, "id", 2L);
    return item;
  }

  private void givenCheck(String code, String regular, String discounted) {
    when(verifier.check(STORE, VARIANT, code))
        .thenReturn(new CodeCheck(true, true, new BigDecimal(regular), new BigDecimal(discounted)));
  }

  @Test
  void offerSavesCodeThatDiscountsTheItem() {
    givenCheck("HOLIDAY35", "275", "178.75");

    assertThat(service.offer(1L, "holiday35", PromoCodeSource.EMAIL)).isTrue();
    verify(codes).save(any(PromoCode.class));
  }

  @Test
  void offerSkipsCodeThatDoesNotDiscountTheItem() {
    givenCheck("FREESHIP", "275", "275");

    assertThat(service.offer(1L, "FREESHIP", PromoCodeSource.EMAIL)).isFalse();
    verify(codes, never()).save(any());
  }

  @Test
  void addingACodeToAPlatformWithoutCodesIsRefusedWithoutCallingTheStore() {
    when(items.findByIdAndOwnerId(2L, 7L)).thenReturn(Optional.of(wooItem()));

    assertThatThrownBy(() -> service.add(7, 2, "HOLIDAY35"))
        .isInstanceOf(CodesUnsupportedException.class)
        .hasMessage("Discount codes work only on Shopify stores.");
    verifyNoInteractions(verifier);
    verify(codes, never()).save(any());
  }

  @Test
  void emailCodesSkipPlatformsWithoutCodesQuietly() {
    when(items.findById(2L)).thenReturn(Optional.of(wooItem()));

    assertThat(service.offer(2L, "HOLIDAY35", PromoCodeSource.EMAIL)).isFalse();
    verifyNoInteractions(verifier);
  }

  @Test
  void codesOnSomeoneElsesItemLookLikeTheItemDoesNotExist() {
    assertThatThrownBy(() -> service.list(8, 1)).isInstanceOf(ItemNotFoundException.class);
    assertThatThrownBy(() -> service.add(8, 1, "HOLIDAY35")).isInstanceOf(ItemNotFoundException.class);
    assertThatThrownBy(() -> service.remove(8, 1, 5)).isInstanceOf(ItemNotFoundException.class);
    verifyNoInteractions(verifier);
  }
}
