package com.notMilanGurung.banana.backend.user;

import jakarta.validation.constraints.Email;

public record UpdateEmailRequest(
    @Email(message = "Invalid email format")
    String email) {
}
