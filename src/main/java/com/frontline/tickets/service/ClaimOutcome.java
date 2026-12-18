package com.frontline.tickets.service;

import com.frontline.tickets.dto.ClaimResponse;

/**
 * The result of a claim request. The created flag is false when the request was a retry and the
 * original claim was returned instead of issuing a new ticket.
 */
public record ClaimOutcome(ClaimResponse claim, boolean created) {
}
