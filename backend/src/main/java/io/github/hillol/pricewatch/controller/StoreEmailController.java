package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.security.SignedInUser;
import io.github.hillol.pricewatch.service.mail.InboxService;
import io.github.hillol.pricewatch.service.mail.StoreEmail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StoreEmailController {

  private final InboxService inbox;

  public StoreEmailController(InboxService inbox) {
    this.inbox = inbox;
  }

  /** Store addresses are the admin's own Gmail, so only the admin sees them. */
  @GetMapping("/items/{itemId}/store-email")
  public StoreEmail storeEmail(@AuthenticationPrincipal SignedInUser user, @PathVariable long itemId) {
    return user.isAdmin() ? inbox.storeEmail(user.getUserId(), itemId) : StoreEmail.off();
  }
}