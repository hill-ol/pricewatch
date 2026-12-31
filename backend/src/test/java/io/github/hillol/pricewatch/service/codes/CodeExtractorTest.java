package io.github.hillol.pricewatch.service.codes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CodeExtractorTest {

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "Use code HOLIDAY35 at checkout                   | HOLIDAY35",
      "Promo code: SAVE-20                              | SAVE-20",
      "Your code is WELCOME10.                          | WELCOME10",
      "Enter \"BLANKET15\" in your cart                 | BLANKET15",
      "coupon (XMAS2026) ends tonight                   | XMAS2026",
  })
  void findsCodeAfterKeyword(String text, String expected) {
    assertThat(CodeExtractor.candidates(text)).containsExactly(expected);
  }

  @Test
  void findsCodeOnTheNextLine() {
    assertThat(CodeExtractor.candidates("Apply code:\n\n  GIFT_25\n")).containsExactly("GIFT_25");
  }

  @Test
  void dropsTrailingDashOrUnderscore() {
    assertThat(CodeExtractor.candidates("Use code SAVE20- ends tonight")).containsExactly("SAVE20");
    assertThat(CodeExtractor.candidates("Use code SAVE20_ now")).containsExactly("SAVE20");
  }

  @Test
  void matchesAcrossNonBreakingSpace() {
    assertThat(CodeExtractor.candidates("Use code\u00a0HOLIDAY35")).containsExactly("HOLIDAY35");
  }

  @Test
  void ignoresLowerCaseWordsNumbersAndMarketingWords() {
    assertThat(CodeExtractor.candidates("Use it at checkout. Use code TODAY for 2025 deals. Use 2025 now."))
        .isEmpty();
  }

  @Test
  void keepsEachCodeOnceInOrder() {
    assertThat(CodeExtractor.candidates("Use code AAA1. Use code BBB2. Again: use code AAA1."))
        .containsExactly("AAA1", "BBB2");
  }

  @Test
  void stopsAtTheLimit() {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < 20; i++) {
      text.append("Use code CODE").append(i).append('X').append(". ");
    }
    assertThat(CodeExtractor.candidates(text.toString())).hasSize(CodeExtractor.MAX_CANDIDATES);
  }
}
