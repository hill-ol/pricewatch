package io.github.hillol.pricewatch.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

/**
 * Who can reach what. The page and sign-in are open; everything else needs a Google sign-in.
 * The backend does the whole sign-in and gives the browser only a session cookie, so no token
 * ever reaches the page's JavaScript.
 */
@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, GoogleUserService googleUsers) throws Exception {
    http
        .authorizeHttpRequests(requests -> requests
            .requestMatchers("/", "/index.html", "/assets/**", "/favicon.svg", "/invite/*", "/error", "/actuator/health")
            .permitAll()
            .requestMatchers(HttpMethod.POST, "/demo").permitAll()
            .requestMatchers("/invites/**").hasRole("ADMIN")
            .anyRequest().authenticated())
        .oauth2Login(login -> login
            .userInfoEndpoint(userInfo -> userInfo.oidcUserService(googleUsers))
            .defaultSuccessUrl("/", true)
            .failureHandler((request, response, e) -> response.sendRedirect(SignInPages.refused(reason(e)))))
        // A signed-out API call gets a 401 problem rather than a redirect to Google; the page then
        // shows its sign-in button.
        .exceptionHandling(errors -> errors.authenticationEntryPoint(SecurityConfig::unauthorized))
        .logout(logout -> logout.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()))
        // A cookie sign-in needs CSRF protection. spa() puts the token in an XSRF-TOKEN cookie, which
        // the page sends back in an X-XSRF-TOKEN header on every change.
        .csrf(csrf -> csrf.spa());
    return http.build();
  }

  private static String reason(AuthenticationException e) {
    return e instanceof OAuth2AuthenticationException oauth ? oauth.getError().getErrorCode() : "failed";
  }

  private static void unauthorized(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
      throws IOException {
    response.setStatus(HttpStatus.UNAUTHORIZED.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.getWriter().write("""
        {"type":"about:blank","title":"Unauthorized","status":401,"detail":"Sign in to continue."}""");
  }
}
