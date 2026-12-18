package com.frontline.tickets.controller;

import com.frontline.tickets.dto.ClaimRequest;
import com.frontline.tickets.dto.ClaimResponse;
import com.frontline.tickets.service.ClaimOutcome;
import com.frontline.tickets.service.ClaimService;
import com.frontline.tickets.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
@Tag(name = "Claims", description = "Claim tickets for an event and read the claim history.")
public class ClaimController {

    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final ClaimService service;

    public ClaimController(ClaimService service) { this.service = service; }

    @PostMapping
    @Operation(summary = "Claim a ticket",
            description = "Issues one ticket for the given ticket type. A retry with the same "
                    + "Idempotency-Key and the same body returns the original claim instead of "
                    + "issuing a second ticket.")
    @ApiResponse(responseCode = "201", description = "The ticket was issued.",
            headers = @Header(name = "Location", description = "The URI of the new claim."))
    @ApiResponse(responseCode = "200",
            description = "The same key and body were sent again, so the original claim is "
                    + "returned and no new ticket is issued.")
    @ApiResponse(responseCode = "400",
            description = "The Idempotency-Key header is missing or blank, or the body is "
                    + "invalid. The fields map names each problem.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404",
            description = "The event or the ticket type does not exist, or the ticket type "
                    + "belongs to another event.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409",
            description = "The ticket type is sold out, or the key was already used for a "
                    + "different claim.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<ClaimResponse> claim(
            @PathVariable Long eventId,
            @Parameter(description = "A unique value the client generates once per purchase "
                    + "and sends again unchanged on every retry.")
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) @NotBlank String idempotencyKey,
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
    @Operation(summary = "Fetch one claim")
    @ApiResponse(responseCode = "200", description = "The claim.")
    @ApiResponse(responseCode = "404",
            description = "The event does not exist, or the claim does not belong to it.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ClaimResponse get(@PathVariable Long eventId, @PathVariable Long claimId) {
        return service.get(eventId, claimId);
    }

    @GetMapping
    @Operation(summary = "List an event's claims")
    @ApiResponse(responseCode = "200", description = "Every claim issued for the event.")
    @ApiResponse(responseCode = "404", description = "The event does not exist.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<ClaimResponse> list(@PathVariable Long eventId) {
        return service.listForEvent(eventId);
    }
}
