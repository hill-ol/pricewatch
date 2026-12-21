package io.github.hillol.pricewatch.security;

import java.io.Serial;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** Someone signed in: who Google says they are, plus their PriceWatch user id. Kept in the session. */
public class SignedInUser extends DefaultOidcUser {

  @Serial
  private static final long serialVersionUID = 1L;

  private final long userId;
  private final boolean admin;

  public SignedInUser(long userId, boolean admin, OidcUser google) {
    super(admin
            ? AuthorityUtils.createAuthorityList("ROLE_USER", "ROLE_ADMIN")
            : AuthorityUtils.createAuthorityList("ROLE_USER"),
        google.getIdToken(), google.getUserInfo());
    this.userId = userId;
    this.admin = admin;
  }

  public long getUserId() {
    return userId;
  }

  public boolean isAdmin() {
    return admin;
  }
}
