package io.github.hillol.pricewatch.model;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.hillol.pricewatch.TestData;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class WatchedItemTest {

  private static WatchedItem item(String target, String lastPrice, boolean alerted) {
    WatchedItem item = TestData.item().target(target).lastPrice(lastPrice).build();
    item.setAlerted(alerted);
    return item;
  }

  @Test
  void loweringTargetBelowCurrentPriceReArmsAlert() {
    WatchedItem item = item("350.00", "325.00", true);

    item.updateTargetPrice(new BigDecimal("300.00"));

    assertThat(item.getTargetPrice()).isEqualByComparingTo("300.00");
    assertThat(item.isAlerted()).isFalse();
  }

  @Test
  void raisingTargetAbovePriceLeavesUnsentAlertForNextCheck() {
    WatchedItem item = item("250.00", "275.00", false);

    item.updateTargetPrice(new BigDecimal("300.00"));

    assertThat(item.getTargetPrice()).isEqualByComparingTo("300.00");
    assertThat(item.isAlerted()).isFalse();
  }

  @Test
  void stayingAtTargetKeepsAlertSoNoDuplicateEmail() {
    WatchedItem item = item("350.00", "325.00", true);

    item.updateTargetPrice(new BigDecimal("340.00"));

    assertThat(item.isAlerted()).isTrue();
  }

  @Test
  void aCodeThatStillReachesTheNewTargetKeepsTheAlert() {
    WatchedItem item = TestData.item().target("180.00").lastPrice("275.00").bestCode("HOLIDAY35", "178.75").build();
    item.setAlerted(true);

    item.updateTargetPrice(new BigDecimal("200.00"));

    assertThat(item.isAlerted()).isTrue();
  }

  @Test
  void theEffectivePriceIgnoresACodeThatCostsMore() {
    assertThat(TestData.item().lastPrice("100.00").bestCode("WORSE", "120.00").build().getEffectivePrice())
        .isEqualByComparingTo("100.00");
    assertThat(TestData.item().lastPrice("100.00").bestCode("BETTER", "85.00").build().getEffectivePrice())
        .isEqualByComparingTo("85.00");
  }

  @Test
  void theFirstRecordedPriceStaysTheStartingPoint() {
    WatchedItem item = TestData.item().build();

    item.recordPrice(new BigDecimal("100.00"));
    item.recordPrice(new BigDecimal("90.00"));
    item.recordPrice(new BigDecimal("95.00"));

    assertThat(item.getFirstPrice()).isEqualByComparingTo("100.00");
    assertThat(item.getLastPrice()).isEqualByComparingTo("95.00");
  }

  @Test
  void updatingBeforeFirstCheckJustChangesTarget() {
    WatchedItem item = item("100.00", null, false);

    item.updateTargetPrice(new BigDecimal("90.00"));

    assertThat(item.getTargetPrice()).isEqualByComparingTo("90.00");
    assertThat(item.isAlerted()).isFalse();
  }
}
