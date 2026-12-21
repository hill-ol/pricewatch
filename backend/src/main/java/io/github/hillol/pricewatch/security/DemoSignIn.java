package io.github.hillol.pricewatch.security;

import io.github.hillol.pricewatch.model.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** Signs a browser in as a demo account, the way a Google sign-in would. */
@Component
public class DemoSignIn {

  private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();
  private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();

  public void signIn(AppUser user, Instant now, HttpServletRequest request, HttpServletResponse response) {
    SignedInUser principal = SignedInUser.demo(user, now);
    // A new session id, so one planted in this browser before sign-in is useless after it.
    if (request.getSession(false) != null) {
      request.changeSessionId();
    }
    SecurityContext context = holder.createEmptyContext();
    context.setAuthentication(new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "demo"));
    holder.setContext(context);
    contexts.saveContext(context, request, response);
  }
}
