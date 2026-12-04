package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;
import java.util.Map;

import com.notMilanGurung.banana.backend.game.Difficulty;

public record PublicProfileResponse(
    String username,
    UserRole role,
    boolean banned,
    Map<Difficulty, Integer> highScores,
    long totalGames,
    long liveGames,
    int bestStreak,
    LocalDateTime createdAt) {
}
