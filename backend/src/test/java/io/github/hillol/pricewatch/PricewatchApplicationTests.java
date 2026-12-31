package io.github.hillol.pricewatch;

import static io.github.hillol.pricewatch.TestUsers.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.security.DemoCleanup;
import io.github.hillol.pricewatch.security.PendingInvite;
import io.github.hillol.pricewatch.security.SignInPages;
import io.github.hillol.pricewatch.security.SignedInUser;
import io.github.hillol.pricewatch.service.account.InviteService;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Starts the whole app on Postgres, which also checks the Flyway schema matches the entities,
 * and checks who can reach what. Nothing here is rolled back, so users get random ids that
 * no other test uses.
 */
@SpringBootTest(properties = "pricewatch.demo.enabled=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PricewatchApplicationTests {

  @Autowired private MockMvc mvc;
  @Autowired private AppUserRepository users;
  @Autowired private InviteService inviteService;
  @Autowired private WatchedItemRepository items;
  @Autowired private DemoCleanup demoCleanup;
  @Autowired private SessionRepository<? extends Session> sessions;

  private AppUser newUser() {
    return users.save(TestData.person(UUID.randomUUID().toString()));
  }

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

  /**
   * The page's side of CSRF: read the cookie, then send it back in a header. Spring's csrf()
   * helper isn't used here, since it swaps the app's token store for every later test.
   */
  private RequestPostProcessor csrfAs(SignedInUser user) throws Exception {
    return csrfFrom(get("/me").with(as(user)));
  }

  private RequestPostProcessor csrfFrom(MockHttpServletRequestBuilder page) throws Exception {
    Cookie csrf = mvc.perform(page)
        .andExpect(cookie().exists("XSRF-TOKEN"))
        .andReturn().getResponse().getCookie("XSRF-TOKEN");
    return request -> {
      request.setCookies(csrf);
      request.addHeader("X-XSRF-TOKEN", csrf.getValue());
      return request;
    };
  }

  @Test
  void theCsrfCookieLetsThePageSignOut() throws Exception {
    SignedInUser user = TestUsers.signedIn(7, false);

    mvc.perform(post("/logout").with(as(user)).with(csrfAs(user)))
        .andExpect(status().isOk());
  }

  static Stream<Named<MockHttpServletRequestBuilder>> inviteRoutes() {
    return Stream.of(
        Named.of("list", get("/invites")),
        Named.of("create", post("/invites")),
        Named.of("revoke", delete("/invites/1")));
  }

  /** With the CSRF token, so the 403 can only come from the admin rule. */
  @ParameterizedTest
  @MethodSource("inviteRoutes")
  void invitesAreForTheAdminOnly(MockHttpServletRequestBuilder route) throws Exception {
    SignedInUser user = TestUsers.signedIn(7, false);

    mvc.perform(route.with(as(user)).with(csrfAs(user)))
        .andExpect(status().isForbidden());
  }

  @Test
  void theAdminMakesAnInviteLinkThatWorks() throws Exception {
    SignedInUser admin = TestUsers.signedIn(newUser().getId(), true);

    String url = JsonPath.read(mvc.perform(post("/invites").with(as(admin)).with(csrfAs(admin))
            .contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"friend@example.com\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.url").value(startsWith("http://localhost/invite/")))
        .andExpect(jsonPath("$.invite.status").value("OPEN"))
        .andReturn().getResponse().getContentAsString(), "$.url");

    mvc.perform(get(url.substring("http://localhost".length())))
        .andExpect(redirectedUrl(SignInPages.START));
    mvc.perform(get("/invites").with(as(admin)))
        .andExpect(jsonPath("$[*].email").value(hasItem("friend@example.com")));
  }

  @Test
  void anInviteWithNoBodyIsForAnyone() throws Exception {
    SignedInUser admin = TestUsers.signedIn(newUser().getId(), true);

    mvc.perform(post("/invites").with(as(admin)).with(csrfAs(admin)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.invite.email").doesNotExist());
  }

  @Test
  void anInviteEmailMustLookLikeOne() throws Exception {
    SignedInUser admin = TestUsers.signedIn(newUser().getId(), true);

    mvc.perform(post("/invites").with(as(admin)).with(csrfAs(admin))
            .contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"not an email\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.email").exists());
  }

  @Test
  void anInviteLinkIsRememberedAndStartsSignIn() throws Exception {
    String token = inviteService.create(newUser().getId(), null).token();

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
    long id = items.save(TestData.item().owner(owner).build()).getId();

    mvc.perform(get("/items").with(as(TestUsers.signedIn(owner.getId(), false))))
        .andExpect(jsonPath("$[*].id").value(hasItem((int) id)));
    mvc.perform(get("/items").with(as(TestUsers.signedIn(other.getId(), false))))
        .andExpect(jsonPath("$[*].id").value(not(hasItem((int) id))));
    mvc.perform(get("/items/" + id + "/history").with(as(TestUsers.signedIn(other.getId(), false))))
        .andExpect(status().isNotFound());
  }

  /** Starts a demo like the sign-in page does and returns its session cookie. */
  private Cookie startDemo() throws Exception {
    return mvc.perform(post("/demo").with(csrfFrom(get("/demo"))))
        .andExpect(status().isNoContent())
        .andReturn().getResponse().getCookie("SESSION");
  }

  @Test
  void tryTheDemoSignsInToAFreshDemoAccount() throws Exception {
    Cookie demo = startDemo();

    mvc.perform(get("/me").cookie(demo))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Demo visitor"))
        .andExpect(jsonPath("$.demo").value(true));
    mvc.perform(get("/items").cookie(demo))
        .andExpect(jsonPath("$").isNotEmpty());
  }

  @Test
  void eachVisitorGetsTheirOwnDemo() throws Exception {
    int first = JsonPath.read(mvc.perform(get("/items").cookie(startDemo()))
        .andReturn().getResponse().getContentAsString(), "$[0].id");

    mvc.perform(get("/items").cookie(startDemo()))
        .andExpect(jsonPath("$[*].id").value(not(hasItem(first))));
  }

  @Test
  void theSignInPageCanSeeTheDemoIsOn() throws Exception {
    mvc.perform(get("/demo")).andExpect(status().isNoContent());
  }

  @Test
  void startingADemoNeedsTheCsrfToken() throws Exception {
    mvc.perform(post("/demo")).andExpect(status().isForbidden());
  }

  @Test
  void cleaningUpADemoSignsItsBrowserOut() throws Exception {
    Cookie demo = startDemo();

    demoCleanup.run(Instant.now().plus(Duration.ofHours(25)));

    mvc.perform(get("/me").cookie(demo)).andExpect(status().isUnauthorized());
  }
}
