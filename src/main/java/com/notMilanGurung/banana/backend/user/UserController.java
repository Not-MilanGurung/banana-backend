package com.notMilanGurung.banana.backend.user;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.notMilanGurung.banana.backend.auth.AuthPrincipal;
import com.notMilanGurung.banana.backend.auth.CookieService;
import com.notMilanGurung.banana.backend.auth.JwtService;
import com.notMilanGurung.banana.backend.exception.ErrorResponse;
import com.notMilanGurung.banana.backend.game.Difficulty;
import com.notMilanGurung.banana.backend.game.GameService;
import com.notMilanGurung.banana.backend.game.DTO.AdminGameResponse;
import com.notMilanGurung.banana.backend.game.DTO.PublicGameResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/users")
@Tag(name = "Users API", description = "Endpoints for current user profile, public profiles, account settings, and admin user management")
public class UserController {

    private final UserService userService;
    private final GameService gameService;
    private final JwtService jwtService;
    private final CookieService cookieService;

    public UserController(
            UserService userService,
            GameService gameService,
            JwtService jwtService,
            CookieService cookieService) {
        this.userService = userService;
        this.gameService = gameService;
        this.jwtService = jwtService;
        this.cookieService = cookieService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user")
    public ResponseEntity<AuthPrincipal> me(@AuthenticationPrincipal AuthPrincipal user) {
        return ResponseEntity.ok(user);
    }

    @GetMapping("/me/profile")
    @Operation(summary = "Get full personal profile for current user")
    public ResponseEntity<UserProfileResponse> myProfile(@AuthenticationPrincipal AuthPrincipal user) throws ErrorResponse {
        return ResponseEntity.ok(userService.getMyProfile(user.id()));
    }

    @GetMapping("/me/games")
    @Operation(summary = "Get games for current user with optional active and difficulty filters")
    public ResponseEntity<List<AdminGameResponse>> myGames(
            @AuthenticationPrincipal AuthPrincipal user,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Difficulty difficulty) throws ErrorResponse {
        return ResponseEntity.ok(gameService.getGames(user.id(), active, difficulty));
    }

    @PatchMapping("/me/username")
    @Operation(summary = "Update current user's username")
    public ResponseEntity<UserProfileResponse> updateUsername(
            @AuthenticationPrincipal AuthPrincipal user,
            @Valid @RequestBody UpdateUsernameRequest request,
            HttpServletResponse res) throws ErrorResponse {
        UserProfileResponse updated = userService.updateUsername(user.id(), request);
        cookieService.addAuthCookies(
                res,
                jwtService.generateAccessToken(updated.id(), updated.username(), updated.role()),
                jwtService.generateRefreshToken(updated.id()));
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/me/email")
    @Operation(summary = "Update current user's email")
    public ResponseEntity<UserProfileResponse> updateEmail(
            @AuthenticationPrincipal AuthPrincipal user,
            @Valid @RequestBody UpdateEmailRequest request) throws ErrorResponse {
        return ResponseEntity.ok(userService.updateEmail(user.id(), request));
    }

    @PatchMapping("/me/password")
    @Operation(summary = "Update current user's password")
    public ResponseEntity<MessageResponse> updatePassword(
            @AuthenticationPrincipal AuthPrincipal user,
            @Valid @RequestBody UpdatePasswordRequest request,
            HttpServletResponse res) throws ErrorResponse {
        User updated = userService.updatePassword(user.id(), request);
        cookieService.addAuthCookies(
                res,
                jwtService.generateAccessToken(updated.getId(), updated.getUsername(), updated.getRole()),
                jwtService.generateRefreshToken(updated.getId()));
        return ResponseEntity.ok(new MessageResponse("Password updated successfully"));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Schedule current user's account for deletion with a recovery grace period")
    public ResponseEntity<AccountDeletionResponse> deleteMyAccount(
            @AuthenticationPrincipal AuthPrincipal user,
            @Valid @RequestBody DeleteAccountRequest request,
            HttpServletResponse res) throws ErrorResponse {
        AccountDeletionResponse response = userService.deleteMyAccount(user.id(), request);
        cookieService.clearAuthCookies(res);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/profile/{username}")
    @Operation(summary = "Get a user's public profile by username")
    public ResponseEntity<PublicProfileResponse> getPublicProfile(@PathVariable String username) throws ErrorResponse {
        return ResponseEntity.ok(userService.getPublicProfile(username));
    }

    @GetMapping("/profile/{username}/games")
    @Operation(summary = "Get a user's public game history by username")
    public ResponseEntity<List<PublicGameResponse>> getPublicGames(
            @PathVariable String username,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Difficulty difficulty) throws ErrorResponse {
        return ResponseEntity.ok(gameService.getPublicGames(username, active, difficulty));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("")
    @Operation(summary = "Query all users (Admin only)")
    public ResponseEntity<List<AdminUserResponse>> getAllUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) Boolean banned,
            @RequestParam(required = false) Boolean deleted) {
        return ResponseEntity.ok(userService.getAllUsers(search, role, banned, deleted));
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
