package io.github.hillol.pricewatch.controller;

import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.PromoCodeStatus;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.security.SignedInUser;
import io.github.hillol.pricewatch.service.codes.PromoCodeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Discount codes for one item. Adding or removing a code returns the item too, since its best price may change. */
@RestController
@RequestMapping("/items/{itemId}/codes")
public class PromoCodeController {

  private final PromoCodeService service;

  public PromoCodeController(PromoCodeService service) {
    this.service = service;
  }

  @GetMapping
  public List<CodeView> list(@AuthenticationPrincipal SignedInUser user, @PathVariable long itemId) {
    return service.list(user.getUserId(), itemId).stream().map(CodeView::of).toList();
  }

  @PostMapping
  public CodeChange add(
      @AuthenticationPrincipal SignedInUser user, @PathVariable long itemId,
      @Valid @RequestBody AddCodeRequest request) {
    PromoCodeService.Change change = service.add(user.getUserId(), itemId, request.code());
    return new CodeChange(CodeView.of(change.code()), change.item());
  }

  @DeleteMapping("/{codeId}")
  public WatchedItem remove(
      @AuthenticationPrincipal SignedInUser user, @PathVariable long itemId, @PathVariable long codeId) {
    return service.remove(user.getUserId(), itemId, codeId);
  }

  /** The code ends up in a link (/discount/CODE), so only letters, digits, "-" and "_" are allowed. */
  public record AddCodeRequest(
      @NotBlank
      @Pattern(regexp = "\\s*[A-Za-z0-9_-]{1,64}\\s*", message = "can only use letters, numbers, - and _")
      String code) {}

  public record CodeView(
      long id,
      String code,
      PromoCodeStatus status,
      PromoCodeSource source,
      BigDecimal discountedPrice,
      Instant checkedAt) {
    static CodeView of(PromoCode promo) {
      return new CodeView(
          promo.getId(), promo.getCode(), promo.getStatus(), promo.getSource(),
          promo.getDiscountedPrice(), promo.getCheckedAt());
    }
  }

  public record CodeChange(CodeView code, WatchedItem item) {}
}