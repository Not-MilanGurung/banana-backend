package com.notMilanGurung.banana.backend.user;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.notMilanGurung.banana.backend.auth.AuthPrincipal;
import com.notMilanGurung.banana.backend.exception.ErrorResponse;
import com.notMilanGurung.banana.backend.game.Difficulty;
import com.notMilanGurung.banana.backend.game.GameService;
import com.notMilanGurung.banana.backend.game.DTO.AdminGameResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/users")
@Tag(name = "Users API", description = "Endpoints for current user profile and admin user management")
public class UserController {

    private final UserService userService;
    private final GameService gameService;

    public UserController(UserService userService, GameService gameService) {
        this.userService = userService;
        this.gameService = gameService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user")
    public ResponseEntity<AuthPrincipal> me(@AuthenticationPrincipal AuthPrincipal user) {
        return ResponseEntity.ok(user);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("")
    @Operation(summary = "Query all users (Admin only)")
    public ResponseEntity<List<AdminUserResponse>> getAllUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) Boolean banned) {
        return ResponseEntity.ok(userService.getAllUsers(search, role, banned));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{userId}")
    @Operation(summary = "Get a user by ID (Admin only)")
    public ResponseEntity<AdminUserResponse> getUser(@PathVariable UUID userId) throws ErrorResponse {
        return ResponseEntity.ok(userService.getUser(userId));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{userId}/games")
    @Operation(summary = "Get all games for a specific user (Admin only)")
    public ResponseEntity<List<AdminGameResponse>> getUserGames(
            @PathVariable UUID userId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Difficulty difficulty) throws ErrorResponse {
        return ResponseEntity.ok(gameService.getGames(userId, active, difficulty));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{userId}/ban")
    @Operation(summary = "Ban a user with an optional note/reason (Admin only)")
    public ResponseEntity<AdminUserResponse> banUser(
            @PathVariable UUID userId,
            @Valid @RequestBody(required = false) BanUserRequest request,
            @AuthenticationPrincipal AuthPrincipal admin) throws ErrorResponse {
        return ResponseEntity.ok(userService.banUser(userId, admin.id(), request));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{userId}/unban")
    @Operation(summary = "Unban a user (Admin only)")
    public ResponseEntity<AdminUserResponse> unbanUser(@PathVariable UUID userId) throws ErrorResponse {
        return ResponseEntity.ok(userService.unbanUser(userId));
    }
}
