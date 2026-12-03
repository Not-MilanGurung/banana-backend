package com.notMilanGurung.banana.backend.game.DTO;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import com.notMilanGurung.banana.backend.game.Difficulty;
import com.notMilanGurung.banana.backend.game.Game;

public record AdminGameResponse(
    UUID id,
    UUID userId,
    String username,
    int streak,
    boolean active,
    Difficulty difficulty,
    String currentQuestion,
    LocalDateTime createdAt,
    Instant puzzleIssuedAt) {

  public static AdminGameResponse from(Game game) {
    return new AdminGameResponse(
        game.getId(),
        game.getUser().getId(),
        game.getUser().getUsername(),
        game.getStreak(),
        game.isActive(),
        game.getDifficulty(),
        game.getCurrentQuestion(),
        game.getCreatedAt(),
        game.getPuzzleIssuedAt());
  }
}
