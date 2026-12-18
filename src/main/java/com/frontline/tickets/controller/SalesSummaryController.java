package com.frontline.tickets.controller;

import com.frontline.tickets.dto.SalesSummaryResponse;
import com.frontline.tickets.service.SalesSummaryService;
import com.frontline.tickets.web.GlobalExceptionHandler.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events/{eventId}/sales-summary")
@Tag(name = "Sales", description = "See how an event is selling.")
public class SalesSummaryController {

    private final SalesSummaryService service;

    public SalesSummaryController(SalesSummaryService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "Summarise an event's sales",
            description = "Reports the tickets sold and the revenue taken for the event, in total "
                    + "and for each ticket type. Revenue adds up the price each buyer actually "
                    + "paid, so later price changes do not alter it.")
    @ApiResponse(responseCode = "200", description = "The sales summary.")
    @ApiResponse(responseCode = "404", description = "The event does not exist.",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public SalesSummaryResponse summarise(@PathVariable Long eventId) {
        return service.summarise(eventId);
    }
}
