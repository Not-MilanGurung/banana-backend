package com.notMilanGurung.banana.backend.auth;

import java.util.UUID;

import com.notMilanGurung.banana.backend.user.User;
import com.notMilanGurung.banana.backend.user.UserRole;

public record AuthPrincipal(UUID id, String username, UserRole role) {
  public static AuthPrincipal from(User u) {
    return new AuthPrincipal(u.getId(), u.getUsername(), u.getRole());
  }
} 
