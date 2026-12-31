package io.github.hillol.pricewatch.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hillol.pricewatch.WithSignedInUser;
import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.StorePlatform;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.service.ItemLimitException;
import io.github.hillol.pricewatch.service.ItemNotFoundException;
import io.github.hillol.pricewatch.service.PriceCheckService;
import io.github.hillol.pricewatch.service.WatchedItemService;
import io.github.hillol.pricewatch.service.store.ProductResolver;
import io.github.hillol.pricewatch.service.store.ResolvedProduct;
import io.github.hillol.pricewatch.service.store.StoreUnavailableException;
import io.github.hillol.pricewatch.service.store.UnsupportedLinkException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Covers the HTTP layer only: request validation, status codes and JSON shape. What the
 * operations actually do to the database is covered by WatchedItemServiceTest. Every request is
 * signed in as user 7; who may call what is covered by PricewatchApplicationTests.
 */
@WebMvcTest(WatchedItemController.class)
@WithSignedInUser(id = WatchedItemControllerTest.USER_ID)
class WatchedItemControllerTest {

  static final long USER_ID = 7;

  @Autowired private MockMvc mockMvc;

  @MockitoBean private WatchedItemService service;
  @MockitoBean private PriceCheckService priceChecks;
  @MockitoBean private ProductResolver products;

  private static final String PRODUCT_URL =
      "https://example.com/collections/sale/products/blanket?variant=123&utm_source=google";
  private static final String CLEAN_URL = "https://example.com/products/blanket?variant=123";

  private static final String VALID_ITEM = """
      {
        "name": "Blanket",
        "targetPrice": 100.00,
        "productUrl": "%s"
      }
      """.formatted(PRODUCT_URL);

  private static final ResolvedProduct RESOLVED = new ResolvedProduct(
      StorePlatform.SHOPIFY, "example.com", "gid://shopify/ProductVariant/123", CLEAN_URL, new BigDecimal("90.00"));

  private static WatchedItem blanket(String targetPrice) {
    return new WatchedItem(
        StorePlatform.SHOPIFY, "example.myshopify.com", "gid://shopify/ProductVariant/123", "Blanket",
        new BigDecimal(targetPrice), "https://example.com/products/blanket");
  }

  /**
   * Makes the link resolve to a Shopify variant priced at 90, service.create return an item
   * built from what the controller passed in, and recording the first price set it.
   */
  private void givenCreateEchoesInput() {
    when(products.resolve(anyString())).thenReturn(RESOLVED);
    when(service.create(anyLong(), any(), anyString(), any()))
        .thenAnswer(inv -> {
          ResolvedProduct product = inv.getArgument(1);
          return new WatchedItem(product.platform(), product.storeDomain(), product.productRef(),
              inv.getArgument(2), inv.getArgument(3), product.productUrl());
        });
    when(priceChecks.recordFirstPrice(any(), any())).thenAnswer(inv -> {
      WatchedItem item = inv.getArgument(0);
      item.setLastPrice(inv.getArgument(1));
      return item;
    });
  }

  private ResultActions postItem(String productUrl) throws Exception {
    return postJson(VALID_ITEM.replace(PRODUCT_URL, productUrl));
  }

  private ResultActions postJson(String json) throws Exception {
    return mockMvc.perform(post("/items").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private ResultActions patchTarget(long id, String targetPrice) throws Exception {
    return mockMvc.perform(patch("/items/" + id).with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"targetPrice\": " + targetPrice + "}"));
  }

  // --- POST /items ---

  @Test
  void createsValidItem() throws Exception {
    givenCreateEchoesInput();

    postJson(VALID_ITEM)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("Blanket"))
        .andExpect(jsonPath("$.targetPrice").value(100.00))
        .andExpect(jsonPath("$.platform").value("SHOPIFY"))
        .andExpect(jsonPath("$.productRef").value("gid://shopify/ProductVariant/123"));

    verify(service).create(USER_ID, RESOLVED, "Blanket", new BigDecimal("100.00"));
  }

  @Test
  void acceptsLinksLongerThanTheColumnSinceOnlyTheCleanLinkIsSaved() throws Exception {
    givenCreateEchoesInput();

    postItem(PRODUCT_URL + "&gclid=" + "x".repeat(400))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.productUrl").value(CLEAN_URL));
  }

  @Test
  void rejectsLinksPastTheInputLimit() throws Exception {
    postItem("https://example.com/p?q=" + "x".repeat(2048))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.productUrl").value("is too long"));

    verifyNoInteractions(service, products);
  }

  @Test
  void createPastTheLimitIs409() throws Exception {
    givenCreateEchoesInput();
    doThrow(new ItemLimitException(25)).when(service).create(anyLong(), any(), anyString(), any());

    postJson(VALID_ITEM)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("You can watch up to 25 items. Remove one to add another."));
  }

  @Test
  void createRecordsThePriceFoundWhileResolving() throws Exception {
    givenCreateEchoesInput();

    postJson(VALID_ITEM)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.lastPrice").value(90.00));
  }

  @Test
  void unsupportedLinkIsAFieldErrorOnProductUrl() throws Exception {
    when(products.resolve(anyString())).thenThrow(new UnsupportedLinkException(
        "isn't a product page PriceWatch can track. It works with Shopify and WooCommerce stores."));

    postJson(VALID_ITEM)
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("Some fields are invalid."))
        .andExpect(jsonPath("$.errors.productUrl")
            .value("isn't a product page PriceWatch can track. It works with Shopify and WooCommerce stores."));

    verifyNoInteractions(service);
  }

  @Test
  void unreachableStoreIs502() throws Exception {
    when(products.resolve(anyString())).thenThrow(new StoreUnavailableException("timed out"));

    postJson(VALID_ITEM)
        .andExpect(status().isBadGateway());

    verifyNoInteractions(service);
  }

  @Test
  void rejectsMissingFieldsAndNamesEachOne() throws Exception {
    postJson("""
        {"name": "Blanket", "targetPrice": 100.00}
        """)
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("Some fields are invalid."))
        .andExpect(jsonPath("$.errors.productUrl").value("must not be blank"))
        .andExpect(jsonPath("$.errors.name").doesNotExist());

    verifyNoInteractions(service, products);
  }

  @Test
  void reportsTheRequiredRuleWhenAFieldBreaksSeveral() throws Exception {
    // "" breaks both @NotBlank and @Pattern. "must not be blank" is the useful one to show.
    postItem("")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.productUrl").value("must not be blank"));
  }

  @Test
  void malformedJsonIsAProblemResponseToo() throws Exception {
    postJson("{not json")
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

    verifyNoInteractions(service);
  }

  @ParameterizedTest
  @ValueSource(strings = {"javascript:alert(1)", "ftp://example.com/p", "example.com/p", "https://"})
  void rejectsProductUrlsThatAreNotHttp(String productUrl) throws Exception {
    postItem(productUrl)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.productUrl").value("must be an http(s) URL"));

    verifyNoInteractions(service, products);
  }

  @Test
  void rejectsNameLongerThanTheDatabaseColumn() throws Exception {
    postJson(VALID_ITEM.replace("\"Blanket\"", "\"" + "x".repeat(256) + "\""))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(service);
  }

  @Test
  void rejectsNonPositiveTargetPrice() throws Exception {
    postJson(VALID_ITEM.replace("100.00", "0"))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(service);
  }

  // --- GET /items/{id}/history ---

  @Test
  void returnsPriceHistoryAsPricePoints() throws Exception {
    WatchedItem item = blanket("100.00");
    when(service.history(USER_ID, 1L)).thenReturn(List.of(
        new PriceCheck(item, new BigDecimal("120.00"), Instant.parse("2026-11-01T00:00:00Z")),
        new PriceCheck(item, new BigDecimal("95.00"), Instant.parse("2026-11-02T00:00:00Z"))));

    mockMvc.perform(get("/items/1/history"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].price").value(120.00))
        .andExpect(jsonPath("$[0].checkedAt").value("2026-11-01T00:00:00Z"))
        .andExpect(jsonPath("$[1].price").value(95.00));
  }

  @Test
  void historyReturns404ForUnknownItem() throws Exception {
    when(service.history(USER_ID, 99L)).thenThrow(new ItemNotFoundException(99L));

    mockMvc.perform(get("/items/99/history"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("No item with id 99"));
  }

  // --- PATCH /items/{id} ---

  @Test
  void updatesTargetPrice() throws Exception {
    when(service.updateTargetPrice(USER_ID, 1L, new BigDecimal("80.00"))).thenReturn(blanket("80.00"));

    patchTarget(1L, "80.00")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.targetPrice").value(80.00));
  }

  @Test
  void rejectsNonPositiveTargetOnUpdate() throws Exception {
    patchTarget(1L, "-5")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.targetPrice").value("must be greater than 0"));

    verifyNoInteractions(service);
  }

  @Test
  void updateReturns409WhenAPriceCheckSavedTheItemFirst() throws Exception {
    when(service.updateTargetPrice(USER_ID, 1L, new BigDecimal("80.00")))
        .thenThrow(new ObjectOptimisticLockingFailureException(WatchedItem.class, 1L));

    patchTarget(1L, "80.00")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail")
            .value("This item was just updated by a price check. Please try again."));
  }

  @Test
  void updateReturns404ForUnknownItem() throws Exception {
    when(service.updateTargetPrice(USER_ID, 99L, new BigDecimal("80.00"))).thenThrow(new ItemNotFoundException(99L));

    patchTarget(99L, "80.00")
        .andExpect(status().isNotFound());
  }

  // --- DELETE /items/{id} ---

  @Test
  void deletesItem() throws Exception {
    mockMvc.perform(delete("/items/1").with(csrf()))
        .andExpect(status().isNoContent());

    verify(service).delete(USER_ID, 1L);
  }

  @Test
  void deleteReturns404ForUnknownItem() throws Exception {
    doThrow(new ItemNotFoundException(99L)).when(service).delete(USER_ID, 99L);

    mockMvc.perform(delete("/items/99").with(csrf()))
        .andExpect(status().isNotFound());
  }
}
