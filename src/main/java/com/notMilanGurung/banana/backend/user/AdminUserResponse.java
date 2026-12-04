package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminUserResponse(
    UUID id,
    String username,
    String email,
    int highScore,
    UserRole role,
    boolean banned,
    String banReason,
    LocalDateTime bannedAt,
    LocalDateTime deletedAt,
    LocalDateTime scheduledDeletionAt,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {

  public static AdminUserResponse from(User user) {
    return new AdminUserResponse(
        user.getId(),
        user.getUsername(),
        user.getEmail(),
        user.getHighScore(),
        user.getRole(),
        user.isBanned(),
        user.getBanReason(),
        user.getBannedAt(),
        user.getDeletedAt(),
        user.getScheduledDeletionAt(),
        user.getCreatedAt(),
        user.getUpdatedAt());
  }
}
