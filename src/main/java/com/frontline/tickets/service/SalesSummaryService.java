package com.frontline.tickets.service;

import com.frontline.tickets.dto.SalesSummaryResponse;
import com.frontline.tickets.dto.TierSalesResponse;
import com.frontline.tickets.exception.NotFoundException;
import com.frontline.tickets.model.Claim;
import com.frontline.tickets.model.TicketType;
import com.frontline.tickets.repository.ClaimRepository;
import com.frontline.tickets.repository.EventRepository;
import com.frontline.tickets.repository.TicketTypeRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Builds the sales summary for an event from its claim history. Revenue is the sum of the price
 * each buyer actually paid, as stored on their claim, so a later price change never rewrites what
 * the event has already earned. The summary only reads, so it never changes any claim.
 */
@Service
public class SalesSummaryService {

    private final ClaimRepository claims;
    private final TicketTypeRepository ticketTypes;
    private final EventRepository events;

    public SalesSummaryService(ClaimRepository claims, TicketTypeRepository ticketTypes,
                               EventRepository events) {
        this.claims = claims;
        this.ticketTypes = ticketTypes;
        this.events = events;
    }

    /**
     * Summarises an event's sales. Every current ticket type is listed, including those with no
     * sales yet, followed by any deleted ticket type that still has claims against it.
     */
    public SalesSummaryResponse summarise(Long eventId) {
        if (!events.existsById(eventId)) {
            throw new NotFoundException("Event " + eventId + " not found");
        }
        Map<Long, List<Claim>> claimsByTicketType = claims.findByEventId(eventId).stream()
                .collect(Collectors.groupingBy(Claim::getTicketTypeId, TreeMap::new,
                        Collectors.toList()));

        List<TierSalesResponse> tiers = new ArrayList<>();
        for (TicketType ticketType : ticketTypes.findByEventId(eventId)) {
            List<Claim> sold = claimsByTicketType.remove(ticketType.getId());
            tiers.add(currentTier(ticketType, sold == null ? List.of() : sold));
        }
        claimsByTicketType.forEach(
                (ticketTypeId, sold) -> tiers.add(deletedTier(ticketTypeId, sold)));

        long ticketsSold = tiers.stream().mapToLong(TierSalesResponse::sold).sum();
        BigDecimal totalRevenue = tiers.stream()
                .map(TierSalesResponse::revenue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new SalesSummaryResponse(eventId, ticketsSold, totalRevenue, tiers);
    }

    // Remaining seats never go below zero, because the existing update endpoint can lower a
    // capacity below the tickets already issued and those tickets stay valid.
    private static TierSalesResponse currentTier(TicketType ticketType, List<Claim> sold) {
        int remaining = Math.max(0, ticketType.getCapacity() - sold.size());
        return new TierSalesResponse(ticketType.getId(), ticketType.getName(),
                ticketType.getCapacity(), sold.size(), remaining, revenueOf(sold));
    }

    private static TierSalesResponse deletedTier(Long ticketTypeId, List<Claim> sold) {
        return new TierSalesResponse(ticketTypeId, null, null, sold.size(), null, revenueOf(sold));
    }

    private static BigDecimal revenueOf(List<Claim> sold) {
        return sold.stream().map(Claim::getPricePaid).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
