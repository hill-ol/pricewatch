package io.github.hillol.pricewatch;

import static io.github.hillol.pricewatch.TestUsers.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.Invite;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.InviteRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.security.PendingInvite;
import io.github.hillol.pricewatch.security.SignInPages;
import io.github.hillol.pricewatch.security.SignedInUser;
import io.github.hillol.pricewatch.service.InviteTokens;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Starts the whole app on Postgres, which also checks the Flyway schema matches the entities,
 * and checks who can reach what. Nothing here is rolled back, so users get random ids that
 * no other test uses.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PricewatchApplicationTests {

  @Autowired private MockMvc mvc;
  @Autowired private AppUserRepository users;
  @Autowired private InviteRepository invites;
  @Autowired private WatchedItemRepository items;

  private AppUser newUser() {
    String subject = UUID.randomUUID().toString();
    return users.save(new AppUser("google", subject, subject + "@example.com", "Someone", null, Instant.now()));
  }
  @Autowired private SessionRepository<? extends Session> sessions;

  @Test
  void healthIsUpAndIsTheOnlyActuatorEndpoint() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
    mvc.perform(get("/actuator/env").with(as(TestUsers.signedIn(1, true))))
        .andExpect(status().isNotFound());
  }

  @Test
  void signedOutApiCallsGetA401Problem() throws Exception {
    mvc.perform(get("/items"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("Sign in to continue."));
    mvc.perform(get("/me")).andExpect(status().isUnauthorized());
  }

  @Test
  void signInStartsAtGoogle() throws Exception {
    mvc.perform(get("/oauth2/authorization/google"))
        .andExpect(status().isFound())
        .andExpect(redirectedUrlPattern("https://accounts.google.com/**"));
  }

  @Test
  void meSaysWhoIsSignedIn() throws Exception {
    mvc.perform(get("/me").with(as(TestUsers.signedIn(7, true))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("user7@example.com"))
        .andExpect(jsonPath("$.admin").value(true));
  }

  @Test
  void changesNeedTheCsrfToken() throws Exception {
    mvc.perform(post("/items").with(as(TestUsers.signedIn(7, false)))
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isForbidden());
  }

  /** The page's side of CSRF: read the cookie, send it back in a header. */
  @Test
  void theCsrfCookieLetsThePageSignOut() throws Exception {
    SignedInUser user = TestUsers.signedIn(7, false);
    Cookie csrf = mvc.perform(get("/me").with(as(user)))
        .andExpect(cookie().exists("XSRF-TOKEN"))
        .andReturn().getResponse().getCookie("XSRF-TOKEN");

    mvc.perform(post("/logout").with(as(user)).cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
        .andExpect(status().isOk());
  }

  @Test
  void anInviteLinkIsRememberedAndStartsSignIn() throws Exception {
    AppUser admin = newUser();
    String token = InviteTokens.newToken();
    invites.save(new Invite(InviteTokens.hash(token), null, admin, Instant.now(), Instant.now().plus(Duration.ofDays(7))));

    Cookie sessionCookie = mvc.perform(get("/invite/" + token))
        .andExpect(redirectedUrl(SignInPages.START))
        .andReturn().getResponse().getCookie("SESSION");

    // The token waits in the session, in Postgres, for when Google sends them back.
    String sessionId = new String(Base64.getDecoder().decode(sessionCookie.getValue()), StandardCharsets.UTF_8);
    Session session = sessions.findById(sessionId);
    assertThat(session.<String>getAttribute(PendingInvite.ATTRIBUTE)).isEqualTo(token);
  }

  @Test
  void anUnknownInviteLinkGoesStraightBackWithTheReason() throws Exception {
    mvc.perform(get("/invite/made-up"))
        .andExpect(redirectedUrl("/?signin=not_invited"));
  }

  @Test
  void peopleOnlySeeTheirOwnItems() throws Exception {
    AppUser owner = newUser();
    AppUser other = newUser();
    WatchedItem item = new WatchedItem("example.myshopify.com", "gid://shopify/ProductVariant/1", "Blanket",
        new BigDecimal("100.00"), "https://example.com/p");
    item.setOwner(owner);
    long id = items.save(item).getId();

    mvc.perform(get("/items").with(as(TestUsers.signedIn(owner.getId(), false))))
        .andExpect(jsonPath("$[*].id").value(hasItem((int) id)));
    mvc.perform(get("/items").with(as(TestUsers.signedIn(other.getId(), false))))
        .andExpect(jsonPath("$[*].id").value(not(hasItem((int) id))));
    mvc.perform(get("/items/" + id + "/history").with(as(TestUsers.signedIn(other.getId(), false))))
        .andExpect(status().isNotFound());
  }
}
