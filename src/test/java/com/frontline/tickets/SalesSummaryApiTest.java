package com.frontline.tickets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers the sales summary from the outside. Event 1 is seeded with ticket type 1 at 150.00 for
 * 500 seats and ticket type 2 at 100.00 for 50 seats, while event 2 has ticket type 3 at 300.00
 * for 5 seats. Each test starts from a fresh context, so no claim from one test leaks into another.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SalesSummaryApiTest {

    private static final String SUMMARY_URI = "/api/events/{eventId}/sales-summary";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void reportsEveryTicketTypeWithZeroSalesBeforeAnyClaim() throws Exception {
        mockMvc.perform(get(SUMMARY_URI, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(1))
                .andExpect(jsonPath("$.ticketsSold").value(0))
                .andExpect(jsonPath("$.totalRevenue").value(0))
                .andExpect(jsonPath("$.tiers.length()").value(2))
                .andExpect(jsonPath("$.tiers[0].sold").value(0))
                .andExpect(jsonPath("$.tiers[0].remaining").value(500))
                .andExpect(jsonPath("$.tiers[1].remaining").value(50));
    }

    @Test
    void addsUpTicketsAndRevenuePerTicketTypeAndInTotal() throws Exception {
        claim(1, 1, "key-1", "ama@example.com");
        claim(1, 1, "key-2", "kofi@example.com");
        claim(1, 2, "key-3", "esi@example.com");

        mockMvc.perform(get(SUMMARY_URI, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketsSold").value(3))
                .andExpect(jsonPath("$.totalRevenue").value(400.00))
                .andExpect(jsonPath("$.tiers[0].ticketTypeId").value(1))
                .andExpect(jsonPath("$.tiers[0].name").value("General admission"))
                .andExpect(jsonPath("$.tiers[0].capacity").value(500))
                .andExpect(jsonPath("$.tiers[0].sold").value(2))
                .andExpect(jsonPath("$.tiers[0].remaining").value(498))
                .andExpect(jsonPath("$.tiers[0].revenue").value(300.00))
                .andExpect(jsonPath("$.tiers[1].sold").value(1))
                .andExpect(jsonPath("$.tiers[1].revenue").value(100.00));
    }

    @Test
    void countsARetriedClaimOnlyOnce() throws Exception {
        claim(1, 1, "key-1", "ama@example.com");
        claim(1, 1, "key-1", "ama@example.com");

        mockMvc.perform(get(SUMMARY_URI, 1))
                .andExpect(jsonPath("$.ticketsSold").value(1))
                .andExpect(jsonPath("$.totalRevenue").value(150.00));
    }

    @Test
    void keepsRevenueAtThePricePaidAfterThePriceChanges() throws Exception {
        claim(1, 1, "key-1", "ama@example.com");
        updateTicketType(1, 1, "General admission", "200.00", 500);
        claim(1, 1, "key-2", "kofi@example.com");

        mockMvc.perform(get(SUMMARY_URI, 1))
                .andExpect(jsonPath("$.tiers[0].sold").value(2))
                .andExpect(jsonPath("$.tiers[0].revenue").value(350.00))
                .andExpect(jsonPath("$.totalRevenue").value(350.00));
    }

    @Test
    void showsNoRemainingSeatsWhenCapacityWasLoweredBelowTicketsSold() throws Exception {
        claim(2, 3, "key-1", "ama@example.com");
        claim(2, 3, "key-2", "kofi@example.com");
        claim(2, 3, "key-3", "esi@example.com");
        updateTicketType(2, 3, "Conference pass", "300.00", 2);

        mockMvc.perform(get(SUMMARY_URI, 2))
                .andExpect(jsonPath("$.tiers[0].capacity").value(2))
                .andExpect(jsonPath("$.tiers[0].sold").value(3))
                .andExpect(jsonPath("$.tiers[0].remaining").value(0));
    }

    @Test
    void keepsSalesOfADeletedTicketTypeInTheSummary() throws Exception {
        claim(1, 2, "key-1", "ama@example.com");
        mockMvc.perform(delete("/api/events/1/ticket-types/2"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(SUMMARY_URI, 1))
                .andExpect(jsonPath("$.ticketsSold").value(1))
                .andExpect(jsonPath("$.totalRevenue").value(100.00))
                .andExpect(jsonPath("$.tiers.length()").value(2))
                .andExpect(jsonPath("$.tiers[1].ticketTypeId").value(2))
                .andExpect(jsonPath("$.tiers[1].name").value(nullValue()))
                .andExpect(jsonPath("$.tiers[1].remaining").value(nullValue()))
                .andExpect(jsonPath("$.tiers[1].sold").value(1));
    }

    @Test
    void returnsNotFoundForAnUnknownEvent() throws Exception {
        mockMvc.perform(get(SUMMARY_URI, 99))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Event 99 not found"));
    }

    private void claim(long eventId, long ticketTypeId, String key, String email)
            throws Exception {
        String body = "{\"ticketTypeId\":" + ticketTypeId + ",\"buyerEmail\":\"" + email + "\"}";
        mockMvc.perform(post("/api/events/{eventId}/claims", eventId)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful());
    }

    private void updateTicketType(long eventId, long id, String name, String price,
                                  int capacity) throws Exception {
        String body = "{\"name\":\"" + name + "\",\"price\":" + price
                + ",\"capacity\":" + capacity + "}";
        mockMvc.perform(put("/api/events/{eventId}/ticket-types/{id}", eventId, id)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }
}
