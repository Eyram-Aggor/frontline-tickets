package com.frontline.tickets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers the claim endpoints from the outside: the happy path, retry safety and every error
 * status in the contract. Each test starts from a fresh context, so the seeded events and ticket
 * types are always the same and no claim from one test leaks into another.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ClaimApiTest {

    private static final String CLAIMS_URI = "/api/events/1/claims";
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final String BODY = "{\"ticketTypeId\":1,\"buyerEmail\":\"ama@example.com\"}";

    // Ticket type 3 belongs to event 2 and is seeded with a capacity of 5.
    private static final long SMALL_EVENT_ID = 2L;
    private static final long SMALL_TICKET_TYPE_ID = 3L;
    private static final int SMALL_CAPACITY = 5;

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

    @Test
    void createsAClaimWithALocationAndThePriceSnapshot() throws Exception {
        claim(1L, "key-1", BODY)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/events/1/claims/1")))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.eventId").value(1))
                .andExpect(jsonPath("$.ticketTypeId").value(1))
                .andExpect(jsonPath("$.buyerEmail").value("ama@example.com"))
                .andExpect(jsonPath("$.pricePaid").value(150.00))
                .andExpect(jsonPath("$.claimedAt").exists());
    }

    @Test
    void readsAClaimFromItsLocation() throws Exception {
        String location = claim(1L, "key-1", BODY)
                .andReturn().getResponse().getHeader("Location");

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.buyerEmail").value("ama@example.com"));
    }

    @Test
    void listsTheClaimHistoryForAnEvent() throws Exception {
        claim(1L, "key-1", BODY);
        claim(1L, "key-2", body(2L, "kofi@example.com"));

        mockMvc.perform(get(CLAIMS_URI))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].buyerEmail").value("kofi@example.com"));
    }

    @Test
    void replaysARetryWithoutIssuingASecondTicket() throws Exception {
        claim(1L, "key-1", BODY).andExpect(status().isCreated());

        claim(1L, "key-1", BODY)
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.id").value(1));

        mockMvc.perform(get(CLAIMS_URI)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void replaysARetryEvenAfterTheTicketTypeSellsOut() throws Exception {
        fillSmallTicketType();

        claim(SMALL_EVENT_ID, "key-1", smallBody(1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void issuesTheClaimWhenARetryFollowsAFailedFirstAttempt() throws Exception {
        claim(1L, "key-1", body(99L, "ama@example.com")).andExpect(status().isNotFound());

        claim(1L, "key-1", BODY).andExpect(status().isCreated());
    }

    @Test
    void rejectsAnInvalidBodyWithFieldDetail() throws Exception {
        claim(1L, "key-1", "{\"ticketTypeId\":1,\"buyerEmail\":\"not-an-email\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fields.buyerEmail").exists());
    }

    @Test
    void refusesAClaimForAnUnknownEvent() throws Exception {
        claim(99L, "key-1", BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void refusesAClaimForAnUnknownTicketType() throws Exception {
        claim(1L, "key-1", body(99L, "ama@example.com")).andExpect(status().isNotFound());
    }

    @Test
    void refusesATicketTypeThatBelongsToAnotherEvent() throws Exception {
        claim(1L, "key-1", body(SMALL_TICKET_TYPE_ID, "ama@example.com"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsNotFoundForAnUnknownClaim() throws Exception {
        mockMvc.perform(get(CLAIMS_URI + "/99")).andExpect(status().isNotFound());
    }

    @Test
    void returnsNotFoundForTheHistoryOfAnUnknownEvent() throws Exception {
        mockMvc.perform(get("/api/events/99/claims")).andExpect(status().isNotFound());
    }

    @Test
    void refusesAClaimOnceTheTicketTypeIsSoldOut() throws Exception {
        fillSmallTicketType();

        claim(SMALL_EVENT_ID, "key-extra", smallBody(SMALL_CAPACITY + 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(get("/api/events/2/claims"))
                .andExpect(jsonPath("$.length()").value(SMALL_CAPACITY));
    }

    @Test
    void refusesAKeyReusedForADifferentClaim() throws Exception {
        claim(1L, "key-1", BODY).andExpect(status().isCreated());

        claim(1L, "key-1", body(1L, "kofi@example.com"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void doesNotAllowAClaimToBeReplaced() throws Exception {
        claim(1L, "key-1", BODY);

        mockMvc.perform(put(CLAIMS_URI + "/1")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void doesNotAllowAClaimToBeDeleted() throws Exception {
        claim(1L, "key-1", BODY);

        mockMvc.perform(delete(CLAIMS_URI + "/1")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get(CLAIMS_URI + "/1")).andExpect(status().isOk());
    }

    private ResultActions claim(long eventId, String key, String body) throws Exception {
        return mockMvc.perform(post("/api/events/" + eventId + "/claims")
                .header(IDEMPOTENCY_KEY, key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    // Claims every seat of the small ticket type, using the keys key-1 to key-5.
    private void fillSmallTicketType() throws Exception {
        for (int buyer = 1; buyer <= SMALL_CAPACITY; buyer++) {
            claim(SMALL_EVENT_ID, "key-" + buyer, smallBody(buyer))
                    .andExpect(status().isCreated());
        }
    }

    private static String smallBody(int buyer) {
        return body(SMALL_TICKET_TYPE_ID, "buyer" + buyer + "@example.com");
    }

    private static String body(long ticketTypeId, String buyerEmail) {
        return "{\"ticketTypeId\":" + ticketTypeId + ",\"buyerEmail\":\"" + buyerEmail + "\"}";
    }
}
