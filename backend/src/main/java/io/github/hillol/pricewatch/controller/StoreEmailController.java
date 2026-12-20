package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.service.InboxService;
import io.github.hillol.pricewatch.service.StoreEmail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StoreEmailController {

  private final InboxService inbox;

  public StoreEmailController(InboxService inbox) {
    this.inbox = inbox;
  }

  @GetMapping("/items/{itemId}/store-email")
  public StoreEmail storeEmail(@PathVariable long itemId) {
    return inbox.storeEmail(itemId);
  }
}