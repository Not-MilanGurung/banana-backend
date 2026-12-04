package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;

public record AccountDeletionResponse(
    String message,
    LocalDateTime deletedAt,
    LocalDateTime scheduledDeletionAt,
    long gracePeriodDays) {
}
