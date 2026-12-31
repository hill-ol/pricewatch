package io.github.hillol.pricewatch.service.account;

import java.util.Locale;

/** Someone signed in with Google but may not use PriceWatch. */
public class SignInRefusedException extends RuntimeException {

  public enum Reason {
    /** No account, not the admin, and no invite link. */
    NOT_INVITED,
    INVITE_USED,
    INVITE_EXPIRED,
    /** The invite names a different Google account. */
    WRONG_ACCOUNT,
    /** Google hasn't confirmed they own the email, so it can't be trusted for invites or admin. */
    EMAIL_NOT_VERIFIED;

    /** How the reason appears in the page's URL, e.g. ?signin=invite_used. */
    public String code() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  private final Reason reason;

  public SignInRefusedException(Reason reason) {
    super("Sign-in refused: " + reason);
    this.reason = reason;
  }

  public Reason getReason() {
    return reason;
  }
}
