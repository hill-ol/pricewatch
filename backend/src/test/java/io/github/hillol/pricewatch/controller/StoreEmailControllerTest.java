package io.github.hillol.pricewatch.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hillol.pricewatch.WithSignedInUser;
import io.github.hillol.pricewatch.service.mail.InboxService;
import io.github.hillol.pricewatch.service.mail.StoreEmail;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StoreEmailController.class)
class StoreEmailControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private InboxService inbox;

  @Test
  @WithSignedInUser(id = 7)
  void othersNeverSeeTheAdminsGmailAddresses() throws Exception {
    mockMvc.perform(get("/items/1/store-email"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enabled").value(false))
        .andExpect(jsonPath("$.address").doesNotExist());

    verifyNoInteractions(inbox);
  }

  @Test
  @WithSignedInUser(id = 1, admin = true)
  void theAdminSeesTheStoreAddress() throws Exception {
    when(inbox.storeEmail(1, 3)).thenReturn(
        new StoreEmail(true, "you+pw-the-lola-blanket@gmail.com", null, null, null));

    mockMvc.perform(get("/items/3/store-email"))
        .andExpect(jsonPath("$.enabled").value(true))
        .andExpect(jsonPath("$.address").value("you+pw-the-lola-blanket@gmail.com"));
  }
}
