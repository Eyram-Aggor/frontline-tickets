package com.frontline.tickets.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ClaimRequest(@NotNull Long ticketTypeId, @NotBlank @Email String buyerEmail) {
}
