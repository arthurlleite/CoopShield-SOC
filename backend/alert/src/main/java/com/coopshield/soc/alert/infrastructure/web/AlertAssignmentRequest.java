package com.coopshield.soc.alert.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Nome de usuario (sintetico) do analista responsavel. */
public record AlertAssignmentRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,64}") String assignee
) {
}
