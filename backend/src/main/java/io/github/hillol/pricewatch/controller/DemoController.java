package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.security.DemoSignIn;
import io.github.hillol.pricewatch.service.account.DemoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** "Try the demo". A POST with the CSRF token, so following a link can't make demos. */
@RestController
@ConditionalOnProperty(name = "pricewatch.demo.enabled", havingValue = "true")
public class DemoController {

  private final DemoService demos;
  private final DemoSignIn signIn;

  public DemoController(DemoService demos, DemoSignIn signIn) {
    this.demos = demos;
    this.signIn = signIn;
  }

  /** Lets the sign-in page ask whether the demo is on: 204 here, 404 when this controller is off. */
  @GetMapping("/demo")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void isOn() {}

  @PostMapping("/demo")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void start(HttpServletRequest request, HttpServletResponse response) {
    Instant now = Instant.now();
    signIn.signIn(demos.create(now), now, request, response);
  }
}
