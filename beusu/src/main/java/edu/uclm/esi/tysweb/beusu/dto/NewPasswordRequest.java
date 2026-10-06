package edu.uclm.esi.tysweb.beusu.dto;
import jakarta.validation.constraints.NotBlank;
public record NewPasswordRequest(@NotBlank String token, @NotBlank String password, @NotBlank String passwordConfirmation) {}
