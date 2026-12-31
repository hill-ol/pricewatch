package io.github.hillol.pricewatch;

import io.github.hillol.pricewatch.security.SignedInUser;
import java.time.Instant;
import java.util.List;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Signed-in users for tests, shaped exactly like a real Google sign-in. */
public final class TestUsers {

  private TestUsers() {
  }

  /** What Google would say about this person. */
  public static OidcUser google(String subject, String email, boolean emailVerified) {
    OidcIdToken idToken = OidcIdToken.withTokenValue("id-token")
        .subject(subject)
        .claim("email", email)
        .claim("email_verified", emailVerified)
        .claim("name", "Test User")
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(3600))
        .build();
    return new DefaultOidcUser(List.of(), idToken);
  }

  public static SignedInUser signedIn(long userId, boolean admin) {
    return new SignedInUser(userId, admin, google("subject-" + userId, "user" + userId + "@example.com", true));
  }

  /** What Spring Security holds for this user after a Google sign-in. */
  public static OAuth2AuthenticationToken authentication(SignedInUser user) {
    return new OAuth2AuthenticationToken(user, user.getAuthorities(), "google");
  }

  /** Makes a MockMvc request as this user. */
  public static RequestPostProcessor as(SignedInUser user) {
    return SecurityMockMvcRequestPostProcessors.authentication(authentication(user));
  }
}
