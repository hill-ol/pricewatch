package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.model.Invite;
import io.github.hillol.pricewatch.security.SignedInUser;
import io.github.hillol.pricewatch.service.account.InviteService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** The admin's invite links. Admin only: see SecurityConfig. */
@RestController
@RequestMapping("/invites")
public class InviteController {

  private final InviteService service;

  public InviteController(InviteService service) {
    this.service = service;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public NewInviteView create(
      @AuthenticationPrincipal SignedInUser admin, @Valid @RequestBody(required = false) CreateInviteRequest request) {
    String email = request == null ? null : request.email();
    InviteService.NewInvite created = service.create(admin.getUserId(), email);
    String url = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/invite/{token}").buildAndExpand(created.token()).toUriString();
    return new NewInviteView(InviteView.of(created.invite(), Instant.now()), url);
  }

  @GetMapping
  public List<InviteView> list() {
    Instant now = Instant.now();
    return service.list().stream().map(invite -> InviteView.of(invite, now)).toList();
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void revoke(@PathVariable long id) {
    service.revoke(id);
  }

  public record CreateInviteRequest(@Email @Size(max = 320) String email) {}

  public record InviteView(
      long id, String email, Invite.Status status, Instant createdAt, Instant expiresAt,
      String usedByEmail, Instant usedAt) {
    static InviteView of(Invite invite, Instant now) {
      return new InviteView(
          invite.getId(), invite.getEmail(), invite.statusAt(now), invite.getCreatedAt(),
          invite.getExpiresAt(), invite.getUsedBy() == null ? null : invite.getUsedBy().getEmail(),
          invite.getUsedAt());
    }
  }

  public record NewInviteView(InviteView invite, String url) {}
}
