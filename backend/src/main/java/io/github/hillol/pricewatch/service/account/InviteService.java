package io.github.hillol.pricewatch.service.account;

import io.github.hillol.pricewatch.model.Invite;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.InviteRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The admin's invite links. Who may use one is decided at sign-in, in AccountService. */
@Service
public class InviteService {

  public static final Duration LIFETIME = Duration.ofDays(7);

  private final InviteRepository invites;
  private final AppUserRepository users;

  public InviteService(InviteRepository invites, AppUserRepository users) {
    this.invites = invites;
    this.users = users;
  }

  /** The token only exists here: the database keeps its hash, so the link can't be shown again. */
  public record NewInvite(Invite invite, String token) {}

  /** With an email, only that Google account can use the link. */
  @Transactional
  public NewInvite create(long adminId, String email) {
    String token = InviteTokens.newToken();
    Instant now = Instant.now();
    String lockedTo = email == null || email.isBlank() ? null : email.strip();
    Invite invite = invites.save(new Invite(
        InviteTokens.hash(token), lockedTo, users.getReferenceById(adminId), now, now.plus(LIFETIME)));
    return new NewInvite(invite, token);
  }

  @Transactional(readOnly = true)
  public List<Invite> list() {
    return invites.findAllByOrderByCreatedAtDescIdDesc();
  }

  /** Deletes the link. Someone who already used it keeps their account. */
  @Transactional
  public void revoke(long id) {
    invites.deleteById(id);
  }
}
