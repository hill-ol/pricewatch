package io.github.hillol.pricewatch.security;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.service.account.DemoService;
import java.io.Serial;
import java.time.Instant;
import java.util.Map;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** Someone signed in: who Google says they are, plus their PriceWatch user id. Kept in the session. */
public class SignedInUser extends DefaultOidcUser {

  @Serial
  private static final long serialVersionUID = 1L;

  private final long userId;
  private final boolean admin;
  private final boolean demo;

  public SignedInUser(long userId, boolean admin, OidcUser google) {
    this(userId, admin, false, google);
  }

  private SignedInUser(long userId, boolean admin, boolean demo, OidcUser google) {
    super(admin
            ? AuthorityUtils.createAuthorityList("ROLE_USER", "ROLE_ADMIN")
            : AuthorityUtils.createAuthorityList("ROLE_USER"),
        google.getIdToken(), google.getUserInfo());
    this.userId = userId;
    this.admin = admin;
    this.demo = demo;
  }

  /** A demo has no Google sign-in, so its token is made up and only carries its subject, name and email. */
  public static SignedInUser demo(AppUser user, Instant now) {
    OidcIdToken token = new OidcIdToken("demo", now, now.plus(DemoService.LIFETIME), Map.of(
        IdTokenClaimNames.SUB, user.getSubject(),
        StandardClaimNames.NAME, user.getName(),
        StandardClaimNames.EMAIL, user.getEmail()));
    return new SignedInUser(user.getId(), false, true, new DefaultOidcUser(AuthorityUtils.NO_AUTHORITIES, token));
  }

  public long getUserId() {
    return userId;
  }

  public boolean isAdmin() {
    return admin;
  }

  public boolean isDemo() {
    return demo;
  }
}
