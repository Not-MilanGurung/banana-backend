package com.notMilanGurung.banana.backend.auth;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.notMilanGurung.banana.backend.exception.ErrorResponse;
import com.notMilanGurung.banana.backend.user.AccountCleanupService;
import com.notMilanGurung.banana.backend.user.User;
import com.notMilanGurung.banana.backend.user.UserRepository;

@Service
public class AuthService {

  private static final DateTimeFormatter DELETION_DATE_FMT = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm");

  private final UserRepository userRepository;
  private final BCryptPasswordEncoder passwordEncoder;
  private final AccountCleanupService accountCleanupService;

  public AuthService(
      UserRepository userRepository,
      BCryptPasswordEncoder passwordEncoder,
      AccountCleanupService accountCleanupService) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.accountCleanupService = accountCleanupService;
  }

  /**
   * Register a new user.
   */
  public User register(RegisterRequest request) throws ErrorResponse {
    String username = request.getUsername().trim();
    if (username.length() < 3 || username.length() > 50) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Username must be between 3 and 50 characters");
    }

    LocalDateTime now = LocalDateTime.now();
    Optional<User> existingByUsername = userRepository.findByUsername(username);
    if (existingByUsername.isPresent()) {
      User existing = existingByUsername.get();
      if (existing.isDeletionExpired(now)) {
        accountCleanupService.purgeUser(existing.getId());
      } else {
        throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Username is already taken!");
      }
    }

    String email = normalizeEmail(request.getEmail());
    if (email != null) {
      Optional<User> existingByEmail = userRepository.findByEmail(email);
      if (existingByEmail.isPresent()) {
        User existing = existingByEmail.get();
        if (existing.isDeletionExpired(now)) {
          accountCleanupService.purgeUser(existing.getId());
        } else {
          throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Email is already in use!");
        }
      }
    }

    User user = new User();
    user.setUsername(username);
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode(request.getPassword()));

    return userRepository.save(user);
  }

  /**
   * Login an existing active user.
   */
  public User login(LoginRequest request) throws ErrorResponse {
    User user = authenticateCredentials(request);

    if (user.isBanned()) {
      throw new ErrorResponse(HttpStatus.FORBIDDEN, formatBanMessage(user));
    }

    if (user.isPendingDeletion()) {
      if (user.isDeletionExpired(LocalDateTime.now())) {
        accountCleanupService.purgeUser(user.getId());
        throw new ErrorResponse(
            HttpStatus.GONE,
            "Account Permanently Deleted",
            "Your account deletion grace period has expired and the account has been permanently deleted.");
      }
      throw new ErrorResponse(
          HttpStatus.FORBIDDEN,
          "Account Pending Deletion",
          formatDeletionMessage(user));
    }

    return user;
  }

  /**
   * Recover an account that is pending deletion within its grace period.
   */
  @Transactional
  public User recover(LoginRequest request) throws ErrorResponse {
    User user = authenticateCredentials(request);

    if (user.isBanned()) {
      throw new ErrorResponse(HttpStatus.FORBIDDEN, formatBanMessage(user));
    }

    if (!user.isPendingDeletion()) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Account is not scheduled for deletion");
    }

    if (user.isDeletionExpired(LocalDateTime.now())) {
      accountCleanupService.purgeUser(user.getId());
      throw new ErrorResponse(
          HttpStatus.GONE,
          "Account Permanently Deleted",
          "Account deletion grace period has expired and the account can no longer be recovered.");
    }

    user.setDeletedAt(null);
    user.setScheduledDeletionAt(null);
    return userRepository.save(user);
  }

  private User authenticateCredentials(LoginRequest request) throws ErrorResponse {
    User user = userRepository.findByUsername(request.getUsername().trim())
        .orElseThrow(() -> new ErrorResponse(HttpStatus.BAD_REQUEST, "Invalid username or password"));

    if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
      throw new ErrorResponse(HttpStatus.BAD_REQUEST, "Invalid username or password");
    }
    return user;
  }

  public static String normalizeEmail(String email) {
    if (email == null || email.isBlank()) {
      return null;
    }
    return email.trim().toLowerCase();
  }

  public static String formatBanMessage(User user) {
    String reason = user.getBanReason();
    if (reason != null && !reason.isBlank()) {
      return "Your account has been banned: " + reason;
    }
    return "Your account has been banned";
  }

  public static String formatDeletionMessage(User user) {
    if (user.getScheduledDeletionAt() != null) {
      return "Your account is scheduled for permanent deletion on "
          + user.getScheduledDeletionAt().format(DELETION_DATE_FMT)
          + ". Recover your account before then to keep using it.";
    }
    return "Your account is scheduled for deletion. Recover your account to continue.";
  }

}
