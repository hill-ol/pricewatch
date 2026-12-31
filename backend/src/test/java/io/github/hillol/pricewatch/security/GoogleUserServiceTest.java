package io.github.hillol.pricewatch.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.hillol.pricewatch.TestUsers;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.service.account.AccountService.Profile;
import io.github.hillol.pricewatch.service.account.AccountService;
import io.github.hillol.pricewatch.service.account.SignInRefusedException.Reason;
import io.github.hillol.pricewatch.service.account.SignInRefusedException;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class GoogleUserServiceTest {

  private final AccountService accounts = mock(AccountService.class);
  private final GoogleUserService service = new GoogleUserService(accounts);
  private final MockHttpSession session = new MockHttpSession();

  private static final Profile FRIEND =
      new Profile("google", "friend-id", "friend@example.com", true, "Test User", null);

  @BeforeEach
  void inABrowserSession() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
  }

  @AfterEach
  void clearRequest() {
    RequestContextHolder.resetRequestAttributes();
  }

  private static AppUser user(long id) {
    AppUser user = new AppUser("google", "friend-id", "friend@example.com", "Test User", null, Instant.now());
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

  private SignedInUser signIn() {
    return service.signIn(TestUsers.google("friend-id", "friend@example.com", true));
  }

  private void assertRefusedWith(String code) {
    assertThatThrownBy(this::signIn)
        .isInstanceOfSatisfying(OAuth2AuthenticationException.class,
            e -> assertThat(e.getError().getErrorCode()).isEqualTo(code));
  }

  @Test
  void usesTheInviteThisBrowserOpenedAndForgetsIt() {
    PendingInvite.remember(session, "token");
    when(accounts.signIn(FRIEND, "token")).thenReturn(user(7));

    SignedInUser signedIn = signIn();

    assertThat(signedIn.getUserId()).isEqualTo(7);
    assertThat(signedIn.isAdmin()).isFalse();
    assertThat(PendingInvite.peek(session)).isNull();
  }

  @Test
  void theAdminGetsTheAdminRole() {
    AppUser admin = user(1);
    when(accounts.signIn(any(), any())).thenReturn(admin);
    when(accounts.isAdmin(admin)).thenReturn(true);

    assertThat(signIn().getAuthorities()).extracting(Object::toString).contains("ROLE_ADMIN");
  }

  @Test
  void aRefusalKeepsTheInviteSoAnotherAccountCanTry() {
    PendingInvite.remember(session, "token");
    when(accounts.signIn(FRIEND, "token")).thenThrow(new SignInRefusedException(Reason.WRONG_ACCOUNT));

    assertRefusedWith("wrong_account");
    assertThat(PendingInvite.peek(session)).isEqualTo("token");
  }

  @Test
  void aFirstSignInRacingAnotherTabIsRetried() {
    when(accounts.signIn(FRIEND, null))
        .thenThrow(new DataIntegrityViolationException("duplicate"))
        .thenReturn(user(7));

    assertThat(signIn().getUserId()).isEqualTo(7);
    verify(accounts, times(2)).signIn(eq(FRIEND), any());
  }

  @Test
  void anInviteSomeoneElseUsedAtTheSameMomentIsRefused() {
    when(accounts.signIn(any(), any())).thenThrow(new ObjectOptimisticLockingFailureException(Object.class, 1L));

    assertRefusedWith("invite_used");
  }
}
