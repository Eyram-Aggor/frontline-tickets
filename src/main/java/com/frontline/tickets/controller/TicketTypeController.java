package com.frontline.tickets.controller;

import com.frontline.tickets.dto.TicketTypeRequest;
import com.frontline.tickets.dto.TicketTypeResponse;
import com.frontline.tickets.service.TicketTypeService;
import com.frontline.tickets.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/events/{eventId}/ticket-types")
@Tag(name = "Ticket types", description = "Manage the ticket types on sale for an event.")
public class TicketTypeController {

    private final TicketTypeService service;

    public TicketTypeController(TicketTypeService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "List an event's ticket types")
    @ApiResponse(responseCode = "200", description = "Every ticket type for the event.")
    @ApiResponse(responseCode = "404", description = "The event does not exist.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<TicketTypeResponse> list(@PathVariable Long eventId) {
        return service.listForEvent(eventId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch one ticket type")
    @ApiResponse(responseCode = "200", description = "The ticket type.")
    @ApiResponse(responseCode = "404",
            description = "The event does not exist, or the ticket type does not belong to it.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public TicketTypeResponse get(@PathVariable Long eventId, @PathVariable Long id) {
        return service.get(eventId, id);
    }

    @PostMapping
    @Operation(summary = "Add a ticket type")
    @ApiResponse(responseCode = "201", description = "The ticket type was created.",
            headers = @Header(name = "Location", description = "The URI of the new ticket type."))
    @ApiResponse(responseCode = "400",
            description = "The body is invalid. The fields map names each problem.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "The event does not exist.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<TicketTypeResponse> create(@PathVariable Long eventId,
                                                     @Valid @RequestBody TicketTypeRequest request) {
        TicketTypeResponse created = service.create(eventId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a ticket type")
    @ApiResponse(responseCode = "200", description = "The updated ticket type.")
    @ApiResponse(responseCode = "400",
            description = "The body is invalid. The fields map names each problem.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404",
            description = "The event does not exist, or the ticket type does not belong to it.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public TicketTypeResponse update(@PathVariable Long eventId, @PathVariable Long id,
                                     @Valid @RequestBody TicketTypeRequest request) {
        return service.update(eventId, id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove a ticket type")
    @ApiResponse(responseCode = "204", description = "The ticket type was removed.")
    @ApiResponse(responseCode = "404",
            description = "The event does not exist, or the ticket type does not belong to it.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<Void> delete(@PathVariable Long eventId, @PathVariable Long id) {
        service.delete(eventId, id);
        return ResponseEntity.noContent().build();
    }
}
