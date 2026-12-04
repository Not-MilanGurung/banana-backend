package com.notMilanGurung.banana.backend.user;

import com.fasterxml.jackson.annotation.JsonAlias;

import jakarta.validation.constraints.Size;

public record BanUserRequest(
    @Size(max = 500, message = "Ban reason must be at most 500 characters")
    @JsonAlias("note")
    String reason) {
}
