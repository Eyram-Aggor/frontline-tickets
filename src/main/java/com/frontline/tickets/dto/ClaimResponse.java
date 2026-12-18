package com.frontline.tickets.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ClaimResponse(Long id, Long eventId, Long ticketTypeId, String buyerEmail,
                            BigDecimal pricePaid, Instant claimedAt) {
}
