package io.github.hillol.pricewatch.service.account;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.hillol.pricewatch.TestData;
import io.github.hillol.pricewatch.TestcontainersConfiguration;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.Invite;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.InviteRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({InviteService.class, TestcontainersConfiguration.class})
class InviteServiceTest {

  @Autowired private InviteService service;
  @Autowired private InviteRepository invites;
  @Autowired private AppUserRepository users;
  @Autowired private TestEntityManager entityManager;

  private AppUser admin;

  @BeforeEach
  void anAdmin() {
    admin = users.save(TestData.person("admin"));
  }

  @Test
  void createKeepsOnlyTheTokensHashAndExpiresInAWeek() {
    InviteService.NewInvite created = service.create(admin.getId(), null);

    Invite saved = invites.findByTokenHash(InviteTokens.hash(created.token())).orElseThrow();
    assertThat(saved.getEmail()).isNull();
    assertThat(saved.getExpiresAt()).isEqualTo(saved.getCreatedAt().plus(InviteService.LIFETIME));
    assertThat(saved.statusAt(Instant.now())).isEqualTo(Invite.Status.OPEN);
  }

  @Test
  void aBlankEmailMeansAnyone() {
    assertThat(service.create(admin.getId(), "  ").invite().getEmail()).isNull();
    assertThat(service.create(admin.getId(), " friend@example.com ").invite().getEmail())
        .isEqualTo("friend@example.com");
  }

  @Test
  void listIsNewestFirstAndShowsWhoUsedEach() {
    Invite first = service.create(admin.getId(), null).invite();
    Invite second = service.create(admin.getId(), null).invite();
    AppUser friend = users.save(TestData.person("friend"));
    first.useBy(friend, Instant.now());
    // Without this, list() hands back the objects already in memory and never reads who used them.
    entityManager.flush();
    entityManager.clear();

    // Other test classes may have left invites behind, so look only at these two.
    List<Invite> mine = service.list().stream()
        .filter(i -> i.getId().equals(first.getId()) || i.getId().equals(second.getId()))
        .toList();
    assertThat(mine).extracting(Invite::getId).containsExactly(second.getId(), first.getId());
    assertThat(mine.get(1).getUsedBy().getEmail()).isEqualTo("friend@example.com");
  }

  @Test
  void revokeDeletesTheLinkAndIgnoresUnknownIds() {
    Invite invite = service.create(admin.getId(), null).invite();

    service.revoke(invite.getId());
    service.revoke(999L);

    assertThat(invites.findById(invite.getId())).isEmpty();
  }
}