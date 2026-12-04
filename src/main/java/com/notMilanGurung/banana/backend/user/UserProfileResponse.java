package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import com.notMilanGurung.banana.backend.game.Difficulty;

public record UserProfileResponse(
    UUID id,
    String username,
    String email,
    UserRole role,
    int highScore,
    Map<Difficulty, Integer> highScores,
    long totalGames,
    long liveGames,
    int bestStreak,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    LocalDateTime deletedAt,
    LocalDateTime scheduledDeletionAt) {
}
