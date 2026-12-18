package com.frontline.tickets.controller;

import com.frontline.tickets.dto.ClaimRequest;
import com.frontline.tickets.dto.ClaimResponse;
import com.frontline.tickets.service.ClaimOutcome;
import com.frontline.tickets.service.ClaimService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/events/{eventId}/claims")
public class ClaimController {

    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final ClaimService service;

    public ClaimController(ClaimService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<ClaimResponse> claim(
            @PathVariable Long eventId,
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
            @Valid @RequestBody ClaimRequest request) {
        ClaimOutcome outcome = service.claim(eventId, idempotencyKey, request);
        if (!outcome.created()) {
            return ResponseEntity.ok(outcome.claim());
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(outcome.claim().id()).toUri();
        return ResponseEntity.created(location).body(outcome.claim());
    }

    @GetMapping("/{claimId}")
    public ClaimResponse get(@PathVariable Long eventId, @PathVariable Long claimId) {
        return service.get(eventId, claimId);
    }

    @GetMapping
    public List<ClaimResponse> list(@PathVariable Long eventId) {
        return service.listForEvent(eventId);
    }
}
