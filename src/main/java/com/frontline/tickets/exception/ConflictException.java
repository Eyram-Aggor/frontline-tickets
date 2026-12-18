package com.frontline.tickets.exception;

/**
 * Thrown when a request clashes with the current state of a resource, such as a claim on a sold
 * out ticket type or an idempotency key reused for a different purchase.
 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) { super(message); }
}
