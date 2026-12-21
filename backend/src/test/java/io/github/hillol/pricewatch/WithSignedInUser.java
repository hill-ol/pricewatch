package io.github.hillol.pricewatch;

import io.github.hillol.pricewatch.security.SignedInUser;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.test.context.support.WithSecurityContext;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

/** Runs a test signed in as a PriceWatch user, the same shape as a real Google sign-in. */
@Retention(RetentionPolicy.RUNTIME)
@WithSecurityContext(factory = WithSignedInUser.Factory.class)
public @interface WithSignedInUser {

  long id() default 1;

  boolean admin() default false;

  class Factory implements WithSecurityContextFactory<WithSignedInUser> {
    @Override
    public SecurityContext createSecurityContext(WithSignedInUser annotation) {
      SignedInUser user = TestUsers.signedIn(annotation.id(), annotation.admin());
      SecurityContext context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(new OAuth2AuthenticationToken(user, user.getAuthorities(), "google"));
      return context;
    }
  }
}
