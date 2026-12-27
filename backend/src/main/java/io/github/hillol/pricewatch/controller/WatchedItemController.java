package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.security.SignedInUser;
import io.github.hillol.pricewatch.service.PriceCheckService;
import io.github.hillol.pricewatch.service.ProductResolver;
import io.github.hillol.pricewatch.service.ResolvedProduct;
import io.github.hillol.pricewatch.service.WatchedItemService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** HTTP in and out: validates requests and calls {@link WatchedItemService}. Errors: ApiExceptionHandler. */
@RestController
@RequestMapping("/items")
public class WatchedItemController {

  private final WatchedItemService service;
  private final PriceCheckService priceChecks;
  private final ProductResolver products;

  public WatchedItemController(
      WatchedItemService service, PriceCheckService priceChecks, ProductResolver products) {
    this.service = service;
    this.priceChecks = priceChecks;
    this.products = products;
  }

  @GetMapping
  public List<WatchedItem> list(@AuthenticationPrincipal SignedInUser user) {
    return service.findAll(user.getUserId());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public WatchedItem create(@AuthenticationPrincipal SignedInUser user, @Valid @RequestBody CreateItemRequest request) {
    // Resolved outside create's transaction, so a slow store never holds a database connection.
    ResolvedProduct product = products.resolve(request.productUrl());
    WatchedItem item = service.create(
        user.getUserId(), product.storeDomain(), product.productId(),
        request.name(), request.targetPrice(), product.productUrl());
    return priceChecks.recordFirstPrice(item, product.price());
  }

  @GetMapping("/{id}/history")
  public List<PricePoint> history(@AuthenticationPrincipal SignedInUser user, @PathVariable long id) {
    return service.history(user.getUserId(), id).stream()
        .map(check -> new PricePoint(check.getPrice(), check.getCheckedAt()))
        .toList();
  }

  @PatchMapping("/{id}")
  public WatchedItem updateTarget(
      @AuthenticationPrincipal SignedInUser user, @PathVariable long id,
      @Valid @RequestBody UpdateTargetRequest request) {
    return service.updateTargetPrice(user.getUserId(), id, request.targetPrice());
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@AuthenticationPrincipal SignedInUser user, @PathVariable long id) {
    service.delete(user.getUserId(), id);
  }

  /**
   * Only http(s) links, which blocks "javascript:" links. productUrl may be long because only
   * its cleaned-up form is saved. name's limit matches its column, so long input is a 400, not a 500.
   */
  public record CreateItemRequest(
      @NotBlank
      @Size(max = 255)
      String name,

      @NotNull
      @Positive
      BigDecimal targetPrice,

      @NotBlank
      @Size(max = 2048, message = "is too long")
      @Pattern(regexp = "https?://\\S+", message = "must be an http(s) URL")
      String productUrl) {}

  public record UpdateTargetRequest(@NotNull @Positive BigDecimal targetPrice) {}

  public record PricePoint(BigDecimal price, Instant checkedAt) {}
}
