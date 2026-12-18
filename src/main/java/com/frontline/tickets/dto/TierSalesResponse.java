package com.frontline.tickets.dto;

import java.math.BigDecimal;

/**
 * Sales for one ticket type of an event. When the ticket type has since been deleted, its name,
 * capacity and remaining seats are no longer known and are left null, but the tickets it sold and
 * the revenue they brought in are still reported so that no part of the history disappears.
 */
public record TierSalesResponse(Long ticketTypeId, String name, Integer capacity, long sold,
                                Integer remaining, BigDecimal revenue) {
}
