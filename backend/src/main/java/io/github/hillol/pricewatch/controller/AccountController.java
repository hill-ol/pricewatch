package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.security.PendingInvite;
import io.github.hillol.pricewatch.security.SignInPages;
import io.github.hillol.pricewatch.security.SignedInUser;
import io.github.hillol.pricewatch.service.AccountService;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

  private final AccountService accounts;

  public AccountController(AccountService accounts) {
    this.accounts = accounts;
  }

  public record Me(String name, String email, String pictureUrl, boolean admin, boolean demo) {}

  /** Who's signed in. A 401 means nobody, and the page shows its sign-in button. */
  @GetMapping("/me")
  public Me me(@AuthenticationPrincipal SignedInUser user) {
    return new Me(user.getFullName(), user.getEmail(), user.getPicture(), user.isAdmin(), user.isDemo());
  }

  /**
   * Where invite links point. Remembers the invite for this browser and starts Google sign-in,
   * or goes straight back to the page with the reason if the link can't be used.
   */
  @GetMapping("/invite/{token}")
  public ResponseEntity<Void> openInvite(@PathVariable String token, HttpSession session) {
    String next = accounts.inviteProblem(token)
        .map(reason -> SignInPages.refused(reason.code()))
        .orElseGet(() -> {
          PendingInvite.remember(session, token);
          return SignInPages.START;
        });
    return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(next)).build();
  }
}
