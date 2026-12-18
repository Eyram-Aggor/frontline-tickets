package com.frontline.tickets.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A single ticket issued to a buyer. Claims are never changed after they are saved, so together
 * they form the history that lets a disputed purchase be reconstructed.
 */
public class Claim {
    private final Long id;
    private final Long eventId;
    private final Long ticketTypeId;
    private final String buyerEmail;
    private final BigDecimal pricePaid;
    private final String idempotencyKey;
    private final Instant claimedAt;

    public Claim(Long id, Long eventId, Long ticketTypeId, String buyerEmail, BigDecimal pricePaid,
                 String idempotencyKey, Instant claimedAt) {
        this.id = id;
        this.eventId = eventId;
        this.ticketTypeId = ticketTypeId;
        this.buyerEmail = buyerEmail;
        this.pricePaid = pricePaid;
        this.idempotencyKey = idempotencyKey;
        this.claimedAt = claimedAt;
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public Long getTicketTypeId() { return ticketTypeId; }
    public String getBuyerEmail() { return buyerEmail; }
    public BigDecimal getPricePaid() { return pricePaid; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Instant getClaimedAt() { return claimedAt; }
}
