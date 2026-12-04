package com.notMilanGurung.banana.backend.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePasswordRequest(
    @NotBlank(message = "Current password is required")
    String currentPassword,
    @NotBlank(message = "New password cannot be blank")
    @Size(min = 10, message = "Password must be at least 10 characters long")
    String newPassword) {
}
