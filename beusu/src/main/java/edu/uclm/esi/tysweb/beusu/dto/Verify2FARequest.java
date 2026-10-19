package edu.uclm.esi.tysweb.beusu.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record Verify2FARequest(
    @NotBlank @Email String email,
    @NotNull Integer code
) {}
