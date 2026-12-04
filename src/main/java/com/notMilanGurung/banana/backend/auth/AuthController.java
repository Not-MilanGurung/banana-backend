package com.notMilanGurung.banana.backend.auth;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import com.notMilanGurung.banana.backend.exception.ErrorResponse;
import com.notMilanGurung.banana.backend.user.AccountCleanupService;
import com.notMilanGurung.banana.backend.user.User;
import com.notMilanGurung.banana.backend.user.UserRepository;
import com.notMilanGurung.banana.backend.user.UserResponse;

@RestController
@RequestMapping("/auth")
@Tag(name = "Authentication API", description = "Endpoints for user registration, login, and JWT")
public class AuthController {

  private final AuthService authService;
  private final JwtService jwtService;
  private final CookieService cookieService;
  private final UserRepository userRepository;
  private final AccountCleanupService accountCleanupService;

  public AuthController(
      AuthService authService,
      JwtService jwtService,
      CookieService cookieService,
      UserRepository userRepository,
      AccountCleanupService accountCleanupService) {
    this.authService = authService;
    this.jwtService = jwtService;
    this.cookieService = cookieService;
    this.userRepository = userRepository;
    this.accountCleanupService = accountCleanupService;
  }

  @PostMapping("/register")
  @Operation(summary = "Register a new user")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "User successfully registered"),
      @ApiResponse(responseCode = "400", description = "Username taken")
  })
  public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) throws ErrorResponse {
    return ResponseEntity.status(200).body(UserResponse.from(authService.register(request)));
  }

  @PostMapping("/login")
  @Operation(summary = "Login an existing user")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Login successful!"),
      @ApiResponse(responseCode = "400", description = "Authentication failed")
  })
  public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request,
      HttpServletResponse res) throws ErrorResponse {

    User user = authService.login(request);
    cookieService.addAuthCookies(res,
        jwtService.generateAccessToken(user.getId(), user.getUsername(), user.getRole()),
        jwtService.generateRefreshToken(user.getId()));
    return ResponseEntity.ok(UserResponse.from(user));
  }

  @PostMapping("/recover")
  @Operation(summary = "Recover an account scheduled for deletion within the grace period")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Account recovered and logged in"),
      @ApiResponse(responseCode = "400", description = "Invalid credentials or account not pending deletion"),
      @ApiResponse(responseCode = "410", description = "Account deletion grace period has expired")
  })
  public ResponseEntity<UserResponse> recover(@Valid @RequestBody LoginRequest request,
      HttpServletResponse res) throws ErrorResponse {
    User user = authService.recover(request);
    cookieService.addAuthCookies(res,
        jwtService.generateAccessToken(user.getId(), user.getUsername(), user.getRole()),
        jwtService.generateRefreshToken(user.getId()));
    return ResponseEntity.ok(UserResponse.from(user));
  }

  @PostMapping("/refresh")
  @Operation(summary = "Refresh the access token and refresh token")
  public ResponseEntity<Void> refresh(HttpServletRequest req, HttpServletResponse res) throws ErrorResponse {
    String refresh = cookieService.read(req, CookieService.REFRESH);
    if (refresh == null)
      throw new ErrorResponse(HttpStatus.UNAUTHORIZED, "Invalid Refresh Token");
    try {
      Claims claims = jwtService.parse(refresh);
      if (!"refresh".equals(claims.get("type", String.class))) {
        throw new ErrorResponse(HttpStatus.UNAUTHORIZED, "Invalid Refresh Token");
      }
      UUID id = UUID.fromString(claims.getSubject());
      User user = this.userRepository.findById(id)
                  .orElseThrow(() -> new ErrorResponse(HttpStatus.NOT_FOUND, "User not found"));

      if (user.isBanned()) {
        cookieService.clearAuthCookies(res);
        throw new ErrorResponse(HttpStatus.FORBIDDEN, AuthService.formatBanMessage(user));
      }

      if (user.isPendingDeletion()) {
        cookieService.clearAuthCookies(res);
        if (user.isDeletionExpired(LocalDateTime.now())) {
          accountCleanupService.purgeUser(user.getId());
          throw new ErrorResponse(HttpStatus.UNAUTHORIZED, "Account deletion grace period has expired");
        }
        throw new ErrorResponse(HttpStatus.FORBIDDEN, "Account Pending Deletion", AuthService.formatDeletionMessage(user));
      }

      cookieService.addAuthCookies(res,
          jwtService.generateAccessToken(user.getId(), user.getUsername(), user.getRole()),
          jwtService.generateRefreshToken(user.getId())); // rotates the refresh token
      return ResponseEntity.ok().build();
    } catch (JwtException e) {
      throw new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Error refreshing token. Please try again later");
    }
  }

  @PostMapping("/logout")
  @Operation(summary = "Logout user")
  public ResponseEntity<Void> logout(HttpServletResponse res) {
    cookieService.clearAuthCookies(res);
    return ResponseEntity.ok().build();
  }
}
