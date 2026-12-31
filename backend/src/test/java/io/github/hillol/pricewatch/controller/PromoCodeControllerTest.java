package io.github.hillol.pricewatch.controller;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hillol.pricewatch.TestData;
import io.github.hillol.pricewatch.WithSignedInUser;
import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.PromoCodeStatus;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.service.codes.CodesUnsupportedException;
import io.github.hillol.pricewatch.service.codes.PromoCodeService;
import java.math.BigDecimal;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(PromoCodeController.class)
@WithSignedInUser(id = 7)
class PromoCodeControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private PromoCodeService service;

  private ResultActions addCode(String code) throws Exception {
    return mockMvc.perform(post("/items/1/codes").with(csrf())
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"code\": \"" + code + "\"}"));
  }

  @Test
  void addingACodeReturnsTheCodeAndTheRepricedItem() throws Exception {
    WatchedItem item = TestData.item().id(1).lastPrice("275.00").bestCode("HOLIDAY35", "178.75").build();
    PromoCode promo = TestData.withId(new PromoCode(item, "HOLIDAY35", PromoCodeSource.MANUAL, TestData.NOW), 5);
    promo.applyCheck(PromoCodeStatus.VALID, new BigDecimal("178.75"), TestData.NOW);
    when(service.add(7, 1, "HOLIDAY35")).thenReturn(new PromoCodeService.Change(promo, item));

    addCode("HOLIDAY35")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code.code").value("HOLIDAY35"))
        .andExpect(jsonPath("$.code.status").value("VALID"))
        .andExpect(jsonPath("$.item.bestCode").value("HOLIDAY35"));
  }

  static Stream<String> unsafeCodes() {
    return Stream.of("a/b", "SAVE 20", "", "x".repeat(65));
  }

  /** The code goes into a /discount/CODE link, so nothing may change the path. */
  @ParameterizedTest
  @MethodSource("unsafeCodes")
  void rejectsCodesThatCouldNotSafelyGoInALink(String code) throws Exception {
    addCode(code)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.code").exists());

    verifyNoInteractions(service);
  }

  @Test
  void codesOnAStoreWithoutThemAreABadRequest() throws Exception {
    when(service.add(anyLong(), anyLong(), anyString())).thenThrow(new CodesUnsupportedException());

    addCode("HOLIDAY35")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail").value("Discount codes work only on Shopify stores."));
  }
}
