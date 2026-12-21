package io.github.hillol.pricewatch.security;

import jakarta.servlet.http.HttpSession;

/** The invite link this browser opened, kept in its session until sign-in uses it. */
public final class PendingInvite {

  /** Public only so tests can look inside a stored session. */
  public static final String ATTRIBUTE = "pricewatch.invite-token";

  private PendingInvite() {
  }

  public static void remember(HttpSession session, String token) {
    session.setAttribute(ATTRIBUTE, token);
  }

  /** The token, or null if this browser didn't open an invite link. */
  public static String peek(HttpSession session) {
    return session == null ? null : (String) session.getAttribute(ATTRIBUTE);
  }

  public static void forget(HttpSession session) {
    if (session != null) {
      session.removeAttribute(ATTRIBUTE);
    }
  }
}
