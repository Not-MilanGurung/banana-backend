package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.notMilanGurung.banana.backend.auth.AuthService;
import com.notMilanGurung.banana.backend.exception.ErrorResponse;
import com.notMilanGurung.banana.backend.game.GameRepository;
import com.notMilanGurung.banana.backend.game.GameService;

import jakarta.persistence.criteria.Predicate;

@Service
public class UserService {

  private final UserRepository userRepository;
  private final GameRepository gameRepository;
  private final GameService gameService;
  private final BCryptPasswordEncoder passwordEncoder;
  private final AccountCleanupService accountCleanupService;
  private final long gracePeriodDays;

  public UserService(
      UserRepository userRepository,
      GameRepository gameRepository,
      GameService gameService,
      BCryptPasswordEncoder passwordEncoder,
      AccountCleanupService accountCleanupService,
      @Value("${account.deletion.grace-period-days:30}") long gracePeriodDays) {
    this.userRepository = userRepository;
    this.gameRepository = gameRepository;
    this.gameService = gameService;
    this.passwordEncoder = passwordEncoder;
    this.accountCleanupService = accountCleanupService;
    this.gracePeriodDays = gracePeriodDays;
  }

  @Transactional(readOnly = true)
  public UserProfileResponse getMyProfile(UUID userId) throws ErrorResponse {
    User user = findUserOrThrow(userId);
    return buildUserProfile(user);
  }

  @Transactional(readOnly = true)
  public PublicProfileResponse getPublicProfile(String username) throws ErrorResponse {
    User user = findPublicUserOrThrow(username);
    return new PublicProfileResponse(
        user.getUsername(),
        user.getRole(),
        user.isBanned(),
        gameService.highScoresFor(user),
        gameRepository.countByUser(user),
        gameRepository.countByUserAndActiveTrue(user),
        gameRepository.findBestStreakByUser(user),
        user.getCreatedAt());
  }

  @Transactional
  public UserProfileResponse updateUsername(UUID userId, UpdateUsernameRequest request) throws ErrorResponse {
    User user = findUserOrThrow(userId);
    String nextUsername = request.username().trim();
    if (nextUsername.length() < 3 || nextUsername.length() > 50) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Username must be between 3 and 50 characters");
    }

    if (!nextUsername.equals(user.getUsername())) {
      Optional<User> existingOpt = userRepository.findByUsername(nextUsername);
      if (existingOpt.isPresent()) {
        User existing = existingOpt.get();
        if (existing.isDeletionExpired(LocalDateTime.now())) {
          accountCleanupService.purgeUser(existing.getId());
        } else {
          throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Username is already taken!");
        }
      }
      user.setUsername(nextUsername);
      user = userRepository.save(user);
    }

    return buildUserProfile(user);
  }

  @Transactional
  public UserProfileResponse updateEmail(UUID userId, UpdateEmailRequest request) throws ErrorResponse {
    User user = findUserOrThrow(userId);
    String nextEmail = AuthService.normalizeEmail(request.email());

    if (nextEmail != null && !nextEmail.equals(user.getEmail())) {
      Optional<User> existingOpt = userRepository.findByEmail(nextEmail);
      if (existingOpt.isPresent()) {
        User existing = existingOpt.get();
        if (existing.isDeletionExpired(LocalDateTime.now())) {
          accountCleanupService.purgeUser(existing.getId());
        } else {
          throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Email is already in use!");
        }
      }
    }

    user.setEmail(nextEmail);
    user = userRepository.save(user);
    return buildUserProfile(user);
  }

  @Transactional
  public User updatePassword(UUID userId, UpdatePasswordRequest request) throws ErrorResponse {
    User user = findUserOrThrow(userId);

    if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Current password is incorrect");
    }
    if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "New password must be different from current password");
    }

    user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    return userRepository.save(user);
  }

  @Transactional
  public AccountDeletionResponse deleteMyAccount(UUID userId, DeleteAccountRequest request) throws ErrorResponse {
    User user = findUserOrThrow(userId);

    if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Invalid password");
    }

    LocalDateTime now = LocalDateTime.now();
    LocalDateTime scheduledDeletionAt = now.plusDays(gracePeriodDays);

    user.setDeletedAt(now);
    user.setScheduledDeletionAt(scheduledDeletionAt);
    gameRepository.deactivateAll(user);
    userRepository.save(user);

    return new AccountDeletionResponse(
        "Your account has been scheduled for deletion. You can recover it within " + gracePeriodDays + " days.",
        now,
        scheduledDeletionAt,
        gracePeriodDays);
  }

  @Transactional(readOnly = true)
  public List<AdminUserResponse> getAllUsers(String search, UserRole role, Boolean banned, Boolean deleted) {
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
      if (deleted != null) {
        predicates.add(deleted
            ? cb.isNotNull(root.get("deletedAt"))
            : cb.isNull(root.get("deletedAt")));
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

  private UserProfileResponse buildUserProfile(User user) {
    return new UserProfileResponse(
        user.getId(),
        user.getUsername(),
        user.getEmail(),
        user.getRole(),
        user.getHighScore(),
        gameService.highScoresFor(user),
        gameRepository.countByUser(user),
        gameRepository.countByUserAndActiveTrue(user),
        gameRepository.findBestStreakByUser(user),
        user.getCreatedAt(),
        user.getUpdatedAt(),
        user.getDeletedAt(),
        user.getScheduledDeletionAt());
  }

  private User findPublicUserOrThrow(String username) throws ErrorResponse {
    User user = userRepository.findByUsername(username)
        .orElseThrow(() -> new ErrorResponse(HttpStatus.NOT_FOUND, "User not found"));
    if (user.isPendingDeletion()) {
      throw new ErrorResponse(HttpStatus.NOT_FOUND, "User not found");
    }
    return user;
  }

  private User findUserOrThrow(UUID userId) throws ErrorResponse {
    return userRepository.findById(userId)
        .orElseThrow(() -> new ErrorResponse(HttpStatus.NOT_FOUND, "User not found"));
  }
}
