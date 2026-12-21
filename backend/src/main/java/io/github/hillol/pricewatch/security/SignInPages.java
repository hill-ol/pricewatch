package io.github.hillol.pricewatch.security;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Where sign-in sends the browser. The page reads ?signin=<code> to show why someone wasn't let in. */
public final class SignInPages {

  /** Starts Google sign-in. Spring Security serves it. */
  public static final String START = "/oauth2/authorization/google";

  private SignInPages() {
  }

  public static String refused(String code) {
    return "/?signin=" + URLEncoder.encode(code, StandardCharsets.UTF_8);
  }
}
