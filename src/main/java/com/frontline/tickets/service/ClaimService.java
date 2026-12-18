package com.frontline.tickets.service;

import com.frontline.tickets.dto.ClaimRequest;
import com.frontline.tickets.dto.ClaimResponse;
import com.frontline.tickets.exception.ConflictException;
import com.frontline.tickets.exception.NotFoundException;
import com.frontline.tickets.model.Claim;
import com.frontline.tickets.model.TicketType;
import com.frontline.tickets.repository.ClaimRepository;
import com.frontline.tickets.repository.EventRepository;
import com.frontline.tickets.repository.TicketTypeRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Issues tickets and keeps the claim history. All the rules for claiming live here: retry safety
 * through the idempotency key, the sold out check and the price snapshot.
 */
@Service
public class ClaimService {

    private final ClaimRepository claims;
    private final TicketTypeRepository ticketTypes;
    private final EventRepository events;
    private final Lock claimLock = new ReentrantLock();

    public ClaimService(ClaimRepository claims, TicketTypeRepository ticketTypes,
                        EventRepository events) {
        this.claims = claims;
        this.ticketTypes = ticketTypes;
        this.events = events;
    }

    /**
     * Claims a ticket, or returns the original claim when the same idempotency key arrives again.
     * The key lookup, the capacity check and the save run under one lock, so two identical
     * requests arriving together still produce one ticket and the last seat is never sold twice.
     */
    public ClaimOutcome claim(Long eventId, String idempotencyKey, ClaimRequest request) {
        claimLock.lock();
        try {
            return claims.findByIdempotencyKey(idempotencyKey)
                    .map(existing -> replay(existing, eventId, request))
                    .orElseGet(() -> issue(eventId, idempotencyKey, request));
        } finally {
            claimLock.unlock();
        }
    }

    public ClaimResponse get(Long eventId, Long claimId) {
        requireEvent(eventId);
        return claims.findById(claimId)
                .filter(c -> c.getEventId().equals(eventId))
                .map(ClaimService::toResponse)
                .orElseThrow(() -> new NotFoundException(
                        "Claim " + claimId + " not found for event " + eventId));
    }

    public List<ClaimResponse> listForEvent(Long eventId) {
        requireEvent(eventId);
        return claims.findByEventId(eventId).stream().map(ClaimService::toResponse).toList();
    }

    // A retry is answered with the original claim even if the ticket type has since sold out,
    // because this buyer's ticket already exists. A key reused for a different purchase is refused.
    private ClaimOutcome replay(Claim existing, Long eventId, ClaimRequest request) {
        if (!isSamePurchase(existing, eventId, request)) {
            throw new ConflictException("Idempotency key " + existing.getIdempotencyKey()
                    + " was already used for a different claim");
        }
        return new ClaimOutcome(toResponse(existing), false);
    }

    private boolean isSamePurchase(Claim existing, Long eventId, ClaimRequest request) {
        return existing.getEventId().equals(eventId)
                && existing.getTicketTypeId().equals(request.ticketTypeId())
                && existing.getBuyerEmail().equals(request.buyerEmail());
    }

    // The price is copied onto the claim so that later price changes never alter what the buyer
    // actually paid.
    private ClaimOutcome issue(Long eventId, String idempotencyKey, ClaimRequest request) {
        TicketType ticketType = findTicketType(eventId, request.ticketTypeId());
        requireAvailable(ticketType);
        Claim saved = claims.save(new Claim(null, eventId, ticketType.getId(), request.buyerEmail(),
                ticketType.getPrice(), idempotencyKey, Instant.now()));
        return new ClaimOutcome(toResponse(saved), true);
    }

    private TicketType findTicketType(Long eventId, Long ticketTypeId) {
        requireEvent(eventId);
        return ticketTypes.findById(ticketTypeId)
                .filter(t -> t.getEventId().equals(eventId))
                .orElseThrow(() -> new NotFoundException(
                        "Ticket type " + ticketTypeId + " not found for event " + eventId));
    }

    private void requireAvailable(TicketType ticketType) {
        if (claims.countByTicketTypeId(ticketType.getId()) >= ticketType.getCapacity()) {
            throw new ConflictException("Ticket type " + ticketType.getId() + " is sold out");
        }
    }

    private void requireEvent(Long eventId) {
        if (!events.existsById(eventId)) {
            throw new NotFoundException("Event " + eventId + " not found");
        }
    }

    static ClaimResponse toResponse(Claim c) {
        return new ClaimResponse(c.getId(), c.getEventId(), c.getTicketTypeId(), c.getBuyerEmail(),
                c.getPricePaid(), c.getClaimedAt());
    }
}
