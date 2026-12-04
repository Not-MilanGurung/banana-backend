package com.notMilanGurung.banana.backend.game;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.notMilanGurung.banana.backend.auth.AuthPrincipal;
import com.notMilanGurung.banana.backend.exception.ErrorResponse;
import com.notMilanGurung.banana.backend.game.DTO.AdminGameResponse;
import com.notMilanGurung.banana.backend.game.DTO.AnswerRequest;
import com.notMilanGurung.banana.backend.game.DTO.AnswerResult;
import com.notMilanGurung.banana.backend.game.DTO.GameState;
import com.notMilanGurung.banana.backend.game.DTO.StartRequest;
import com.notMilanGurung.banana.backend.game.DTO.TimeoutRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/game")
@Tag(name = "Game API", description = "Endpoints for playing games and admin game inspection")
public class GameController {

  private final GameService gameService;

  public GameController(GameService gameService) {
    this.gameService = gameService;
  }

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("")
  @Operation(summary = "Query all games with optional user, active status, and difficulty filters (Admin only)")
  public ResponseEntity<List<AdminGameResponse>> getAllGames(
      @RequestParam(required = false) UUID userId,
      @RequestParam(required = false) Boolean active,
      @RequestParam(required = false) Difficulty difficulty) throws ErrorResponse {
    return ResponseEntity.ok(gameService.getGames(userId, active, difficulty));
  }

  @PostMapping("/start")
  public ResponseEntity<GameState> start(@Valid @RequestBody StartRequest req, @AuthenticationPrincipal  AuthPrincipal user)
      throws ErrorResponse {
    return ResponseEntity.ok(gameService.start(user.id(), req.difficulty()));
  }

  @PostMapping("/timeout")
  public ResponseEntity<AnswerResult> timeout(@Valid @RequestBody TimeoutRequest req, @AuthenticationPrincipal AuthPrincipal user)
      throws ErrorResponse {
    return ResponseEntity.ok(gameService.timeout(user.id(), req.gameId()));
  }

  @PostMapping("/answer")
  public ResponseEntity<AnswerResult> answer(@Valid @RequestBody AnswerRequest req,
                                             @AuthenticationPrincipal AuthPrincipal user) throws ErrorResponse {
    return ResponseEntity.ok(gameService.answer(user.id(), req));
  }
}
