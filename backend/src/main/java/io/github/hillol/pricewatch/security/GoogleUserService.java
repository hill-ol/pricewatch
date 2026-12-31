package io.github.hillol.pricewatch.security;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.service.account.AccountService.Profile;
import io.github.hillol.pricewatch.service.account.AccountService;
import io.github.hillol.pricewatch.service.account.SignInRefusedException.Reason;
import io.github.hillol.pricewatch.service.account.SignInRefusedException;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Runs once Google has confirmed who someone is: applies PriceWatch's own rules (who's invited)
 * and records which PriceWatch user they are for the rest of the session.
 */
@Component
public class GoogleUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

  private final OidcUserService google = new OidcUserService();
  private final AccountService accounts;

  public GoogleUserService(AccountService accounts) {
    this.accounts = accounts;
  }

  @Override
  public OidcUser loadUser(OidcUserRequest request) {
    return signIn(google.loadUser(request));
  }

  SignedInUser signIn(OidcUser google) {
    HttpSession session = currentSession();
    AppUser user = signIn(profileOf(google), PendingInvite.peek(session));
    PendingInvite.forget(session);
    return new SignedInUser(user.getId(), accounts.isAdmin(user), google);
  }

  private AppUser signIn(Profile profile, String inviteToken) {
    try {
      return signInOnce(profile, inviteToken);
    } catch (DataIntegrityViolationException e) {
      // Another tab created this user a moment ago, so this is now an ordinary sign-in.
      return signInOnce(profile, inviteToken);
    }
  }

  private AppUser signInOnce(Profile profile, String inviteToken) {
    try {
      return accounts.signIn(profile, inviteToken);
    } catch (SignInRefusedException e) {
      throw refused(e.getReason());
    } catch (ObjectOptimisticLockingFailureException e) {
      // Someone else used the same invite at the same moment.
      throw refused(Reason.INVITE_USED);
    }
  }

  private static Profile profileOf(OidcUser google) {
    return new Profile("google", google.getSubject(), google.getEmail(),
        Boolean.TRUE.equals(google.getEmailVerified()), google.getFullName(), google.getPicture());
  }

  /** The error code becomes ?signin=<code> on the page (see SignInPages). */
  private static OAuth2AuthenticationException refused(Reason reason) {
    return new OAuth2AuthenticationException(new OAuth2Error(reason.code()));
  }

  private static HttpSession currentSession() {
    return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request
        ? request.getRequest().getSession(false)
        : null;
  }
}
