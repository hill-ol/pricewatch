package io.github.hillol.pricewatch.model;

import static io.github.hillol.pricewatch.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.hillol.pricewatch.TestData;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PromoCodeTest {

  private static PromoCode checkedAs(String... results) {
    PromoCode promo = new PromoCode(TestData.item().build(), "HOLIDAY35", PromoCodeSource.MANUAL, NOW);
    for (String result : results) {
      PromoCodeStatus found = PromoCodeStatus.valueOf(result);
      promo.applyCheck(found, found == PromoCodeStatus.VALID ? new BigDecimal("178.75") : null, NOW);
    }
    return promo;
  }

  /** A code that worked once shows as expired, not invalid, until it works again. */
  @ParameterizedTest(name = "{0} ends as {1}")
  @CsvSource({
      "VALID, VALID",
      "INVALID, INVALID",
      "VALID INVALID, EXPIRED",
      "VALID INVALID NOT_APPLICABLE, EXPIRED",
      "VALID INVALID VALID, VALID"})
  void statusFollowsTheCodesHistory(String checks, PromoCodeStatus expected) {
    assertThat(checkedAs(checks.split(" ")).getStatus()).isEqualTo(expected);
  }

  @Test
  void aCodeThatStopsWorkingLosesItsPrice() {
    assertThat(checkedAs("VALID").getDiscountedPrice()).isEqualByComparingTo("178.75");
    assertThat(checkedAs("VALID", "INVALID").getDiscountedPrice()).isNull();
  }
}
