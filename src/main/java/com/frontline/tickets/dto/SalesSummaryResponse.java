package com.frontline.tickets.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * How an event is selling: the tickets issued and the revenue taken, in total and per ticket type.
 */
public record SalesSummaryResponse(Long eventId, long ticketsSold, BigDecimal totalRevenue,
                                   List<TierSalesResponse> tiers) {
}
