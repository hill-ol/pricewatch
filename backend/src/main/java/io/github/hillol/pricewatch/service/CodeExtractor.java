package io.github.hillol.pricewatch.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds likely discount codes in email text, as in "Use code HOLIDAY35" or "Promo code: SAVE-20".
 * Errs toward too many: every candidate is checked with the store, which throws out the wrong ones.
 */
public final class CodeExtractor {

  static final int MAX_CANDIDATES = 10;

  /** \\h also matches the non-breaking spaces marketing emails put between "code" and the code. */
  private static final String SEPARATOR = "[\\s\\h:\"'“”‘’*()\\[\\]-]{1,6}";

  private static final Pattern CANDIDATE = Pattern.compile(
      "(?i:\\b(?:code|coupon|promo|use|enter|apply))"
          + "(?:" + SEPARATOR + "(?i:code|is))*"
          + SEPARATOR
          // 4-24 characters that start and end with a letter or digit, so "SAVE20-" yields SAVE20.
          + "([A-Z0-9][A-Z0-9_-]{2,22}[A-Z0-9])(?![A-Za-z0-9]|[_-][A-Za-z0-9])");

  private static final Pattern HAS_LETTER = Pattern.compile("[A-Z]");

  private static final Set<String> NOT_CODES = Set.of(
      "CODE", "CODES", "PROMO", "COUPON", "CHECKOUT", "TODAY", "SHOP", "FREE", "SALE",
      "YOUR", "HERE", "BELOW", "THIS", "THAT", "WITH", "ONLINE");

  private CodeExtractor() {
  }

  public static List<String> candidates(String text) {
    Set<String> found = new LinkedHashSet<>();
    Matcher matcher = CANDIDATE.matcher(text);
    while (matcher.find() && found.size() < MAX_CANDIDATES) {
      String code = matcher.group(1);
      if (HAS_LETTER.matcher(code).find() && !NOT_CODES.contains(code)) {
        found.add(code);
      }
    }
    return new ArrayList<>(found);
  }
}