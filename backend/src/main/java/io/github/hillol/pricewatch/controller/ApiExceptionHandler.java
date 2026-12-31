package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.service.ItemLimitException;
import io.github.hillol.pricewatch.service.ItemNotFoundException;
import io.github.hillol.pricewatch.service.account.DemoLimitException;
import io.github.hillol.pricewatch.service.codes.CodesUnsupportedException;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import io.github.hillol.pricewatch.service.store.UnsupportedLinkException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every error into an RFC 9457 problem response ({@code application/problem+json}):
 * {@code {"status": 400, "title": "Bad Request", "detail": "...", "errors": {...}}}.
 * Extending ResponseEntityExceptionHandler covers Spring's own errors too, such as malformed JSON.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  /** When a field breaks several rules, report the "it's missing" one: it's the root cause. */
  private static final Set<String> REQUIRED_CODES = Set.of("NotBlank", "NotNull");

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    Map<String, String> errors = new LinkedHashMap<>();
    for (FieldError error : ex.getBindingResult().getFieldErrors()) {
      boolean required = REQUIRED_CODES.contains(error.getCode());
      if (required || !errors.containsKey(error.getField())) {
        errors.put(error.getField(), error.getDefaultMessage());
      }
    }

    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Some fields are invalid.");
    problem.setProperty("errors", errors);
    return handleExceptionInternal(ex, problem, headers, status, request);
  }

  @ExceptionHandler(ItemNotFoundException.class)
  public ProblemDetail handleNotFound(ItemNotFoundException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
  }

  @ExceptionHandler(ItemLimitException.class)
  public ProblemDetail handleItemLimit(ItemLimitException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
  }

  @ExceptionHandler(DemoLimitException.class)
  public ProblemDetail handleDemoLimit(DemoLimitException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
  }

  @ExceptionHandler(CodesUnsupportedException.class)
  public ProblemDetail handleCodesUnsupported(CodesUnsupportedException ex) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
  }

  /** Shaped like a validation error, so the form shows the message under the URL field. */
  @ExceptionHandler(UnsupportedLinkException.class)
  public ProblemDetail handleUnsupportedLink(UnsupportedLinkException ex) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Some fields are invalid.");
    problem.setProperty("errors", Map.of("productUrl", ex.getMessage()));
    return problem;
  }

  /** The store couldn't be reached or gave an answer we couldn't read, e.g. while checking a code. */
  @ExceptionHandler(StoreUnavailableException.class)
  public ProblemDetail handleStoreUnavailable(StoreUnavailableException ex) {
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.BAD_GATEWAY, "Couldn't reach the store to check that. Try again in a minute.");
  }

  /**
   * A price check saved the same item between our load and our save.
   */
  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ProblemDetail handleConcurrentUpdate() {
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.CONFLICT, "This item was just updated by a price check. Please try again.");
  }
}
