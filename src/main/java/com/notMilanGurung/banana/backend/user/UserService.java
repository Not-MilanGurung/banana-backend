package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.notMilanGurung.banana.backend.exception.ErrorResponse;
import com.notMilanGurung.banana.backend.game.GameRepository;

import jakarta.persistence.criteria.Predicate;

@Service
public class UserService {

  private final UserRepository userRepository;
  private final GameRepository gameRepository;

  public UserService(UserRepository userRepository, GameRepository gameRepository) {
    this.userRepository = userRepository;
    this.gameRepository = gameRepository;
  }

  @Transactional(readOnly = true)
  public List<AdminUserResponse> getAllUsers(String search, UserRole role, Boolean banned) {
    Specification<User> spec = (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (search != null && !search.isBlank()) {
        String pattern = "%" + search.trim().toLowerCase() + "%";
        predicates.add(cb.or(
            cb.like(cb.lower(root.get("username")), pattern),
            cb.like(cb.lower(root.get("email")), pattern)));
      }
      if (role != null) {
        predicates.add(cb.equal(root.get("role"), role));
      }
      if (banned != null) {
        predicates.add(cb.equal(root.get("banned"), banned));
      }
      return cb.and(predicates.toArray(Predicate[]::new));
    };

    return userRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"))
        .stream()
        .map(AdminUserResponse::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public AdminUserResponse getUser(UUID userId) throws ErrorResponse {
    User user = findUserOrThrow(userId);
    return AdminUserResponse.from(user);
  }

  @Transactional
  public AdminUserResponse banUser(UUID targetUserId, UUID adminId, BanUserRequest request) throws ErrorResponse {
    User user = findUserOrThrow(targetUserId);

    if (user.getId().equals(adminId)) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "You cannot ban your own account");
    }
    if (user.getRole() == UserRole.ADMIN) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Cannot ban an admin user");
    }
    if (user.isBanned()) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "User is already banned");
    }

    String reason = (request != null && request.reason() != null && !request.reason().isBlank())
        ? request.reason().trim()
        : null;

    user.setBanned(true);
    user.setBanReason(reason);
    user.setBannedAt(LocalDateTime.now());
    gameRepository.deactivateAll(user);

    return AdminUserResponse.from(userRepository.save(user));
  }

  @Transactional
  public AdminUserResponse unbanUser(UUID targetUserId) throws ErrorResponse {
    User user = findUserOrThrow(targetUserId);

    if (!user.isBanned()) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "User is not banned");
    }

    user.setBanned(false);
    user.setBanReason(null);
    user.setBannedAt(null);

    return AdminUserResponse.from(userRepository.save(user));
  }

  private User findUserOrThrow(UUID userId) throws ErrorResponse {
    return userRepository.findById(userId)
        .orElseThrow(() -> new ErrorResponse(HttpStatus.NOT_FOUND, "User not found"));
  }
}
