package com.frontline.tickets.repository;

import com.frontline.tickets.model.Claim;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Stores claims in memory. It offers no update or delete, because the claim history must never
 * be lost.
 */
@Repository
public class ClaimRepository {

    private final Map<Long, Claim> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public List<Claim> findByEventId(Long eventId) {
        return store.values().stream()
                .filter(c -> c.getEventId().equals(eventId))
                .sorted(Comparator.comparing(Claim::getId))
                .toList();
    }

    public Optional<Claim> findById(Long id) { return Optional.ofNullable(store.get(id)); }

    public Optional<Claim> findByIdempotencyKey(String idempotencyKey) {
        return store.values().stream()
                .filter(c -> c.getIdempotencyKey().equals(idempotencyKey))
                .findFirst();
    }

    public long countByTicketTypeId(Long ticketTypeId) {
        return store.values().stream()
                .filter(c -> c.getTicketTypeId().equals(ticketTypeId))
                .count();
    }

    public Claim save(Claim c) {
        Long id = sequence.incrementAndGet();
        Claim saved = new Claim(id, c.getEventId(), c.getTicketTypeId(), c.getBuyerEmail(),
                c.getPricePaid(), c.getIdempotencyKey(), c.getClaimedAt());
        store.put(id, saved);
        return saved;
    }
}
