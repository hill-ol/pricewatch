package io.github.hillol.pricewatch.service.account;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.Invite;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.InviteRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.account.SignInRefusedException.Reason;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Decides who may sign in, and keeps their account up to date. */
@Service
public class AccountService {

  private static final Logger log = LoggerFactory.getLogger(AccountService.class);

  /** What the sign-in provider says about the person signing in. */
  public record Profile(
      String provider, String subject, String email, boolean emailVerified, String name, String pictureUrl) {}

  private final AppUserRepository users;
  private final InviteRepository invites;
  private final WatchedItemRepository items;
  private final String adminEmail;

  public AccountService(
      AppUserRepository users,
      InviteRepository invites,
      WatchedItemRepository items,
      @Value("${pricewatch.admin-email:}") String adminEmail) {
    this.users = users;
    this.invites = invites;
    this.items = items;
    this.adminEmail = adminEmail.strip();
    if (this.adminEmail.isEmpty()) {
      log.warn("PRICEWATCH_ADMIN_EMAIL isn't set, so nobody can sign in for the first time.");
    }
  }

  /**
   * Lets in an existing user, the admin, or someone holding an open invite, and refuses anyone
   * else. inviteToken comes from the invite link they opened, or is null. The admin's sign-in
   * also claims any items from before accounts.
   */
  @Transactional
  public AppUser signIn(Profile profile, String inviteToken) {
    // Only an email Google has confirmed is trusted, since it decides who's admin and who an invite is for.
    if (!profile.emailVerified()) {
      throw new SignInRefusedException(Reason.EMAIL_NOT_VERIFIED);
    }
    Instant now = Instant.now();
    AppUser user = users.findByProviderAndSubject(profile.provider(), profile.subject()).orElse(null);
    if (user != null) {
      user.signedIn(profile.email(), profile.name(), profile.pictureUrl(), now);
    } else {
      Invite invite = isAdmin(profile.email()) ? null : inviteFor(profile.email(), inviteToken, now);
      user = users.save(new AppUser(
          profile.provider(), profile.subject(), profile.email(), profile.name(), profile.pictureUrl(), now));
      if (invite != null) {
        invite.useBy(user, now);
      }
      log.info("New user {}", user.getEmail());
    }
    if (isAdmin(user)) {
      int claimed = items.claimUnowned(user);
      if (claimed > 0) {
        log.info("{} claimed {} item(s) from before accounts", user.getEmail(), claimed);
      }
    }
    return user;
  }

  public boolean isAdmin(AppUser user) {
    return isAdmin(user.getEmail());
  }

  private boolean isAdmin(String email) {
    return !adminEmail.isEmpty() && adminEmail.equalsIgnoreCase(email);
  }

  /**
   * Why an invite link can't be used, or empty if it can. Lets the link fail straight away
   * instead of after Google; sign-in checks it again, along with whose account it's for.
   */
  @Transactional(readOnly = true)
  public Optional<Reason> inviteProblem(String token) {
    return problemWith(findInvite(token), Instant.now());
  }

  private Invite inviteFor(String email, String token, Instant now) {
    Invite invite = findInvite(token);
    Optional<Reason> problem = problemWith(invite, now)
        .or(() -> invite.allows(email) ? Optional.empty() : Optional.of(Reason.WRONG_ACCOUNT));
    if (problem.isPresent()) {
      throw new SignInRefusedException(problem.get());
    }
    return invite;
  }

  private Invite findInvite(String token) {
    return token == null ? null : invites.findByTokenHash(InviteTokens.hash(token)).orElse(null);
  }

  /** Why this invite can't be used, ignoring whose account it's for. */
  private static Optional<Reason> problemWith(Invite invite, Instant now) {
    if (invite == null) {
      return Optional.of(Reason.NOT_INVITED);
    }
    if (invite.getUsedBy() != null) {
      return Optional.of(Reason.INVITE_USED);
    }
    if (!invite.isOpen(now)) {
      return Optional.of(Reason.INVITE_EXPIRED);
    }
    return Optional.empty();
  }
}
