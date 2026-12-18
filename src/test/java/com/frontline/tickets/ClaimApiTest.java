package com.frontline.tickets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Checks how the claim endpoint answers when the Idempotency-Key header is missing or blank.
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ClaimApiTest {

    private static final String CLAIMS_URI = "/api/events/1/claims";
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final String BODY = "{\"ticketTypeId\":1,\"buyerEmail\":\"ama@example.com\"}";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void rejectsAClaimWithoutAnIdempotencyKey() throws Exception {
        mockMvc.perform(post(CLAIMS_URI).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fields['Idempotency-Key']").exists());
    }

    @Test
    void rejectsAClaimWithABlankIdempotencyKey() throws Exception {
        mockMvc.perform(post(CLAIMS_URI).header(IDEMPOTENCY_KEY, "   ")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fields['Idempotency-Key']").exists());
    }

    @Test
    void listsBodyErrorsByFieldAlongsideABlankKey() throws Exception {
        mockMvc.perform(post(CLAIMS_URI).header(IDEMPOTENCY_KEY, "")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buyerEmail\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['Idempotency-Key']").exists())
                .andExpect(jsonPath("$.fields.buyerEmail").exists())
                .andExpect(jsonPath("$.fields.ticketTypeId").exists());
    }
}
