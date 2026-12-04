package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.notMilanGurung.banana.backend.HighScore.HighScoreRepository;
import com.notMilanGurung.banana.backend.game.GameRepository;

/**
 * Permanently purges user accounts whose deletion grace period has expired.
 */
@Service
public class AccountCleanupService {

  private final UserRepository userRepository;
  private final GameRepository gameRepository;
  private final HighScoreRepository highScoreRepository;

  public AccountCleanupService(
      UserRepository userRepository,
      GameRepository gameRepository,
      HighScoreRepository highScoreRepository) {
    this.userRepository = userRepository;
    this.gameRepository = gameRepository;
    this.highScoreRepository = highScoreRepository;
  }

  /**
   * Immediately purges a single user and all dependent records in an independent transaction.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void purgeUser(UUID userId) {
    userRepository.findById(userId).ifPresent(this::deleteUserAndRelatedData);
  }

  /**
   * Periodically removes all accounts past their scheduled deletion timestamp.
   */
  @Scheduled(cron = "${account.deletion.cleanup-cron:0 0 * * * *}")
  @Transactional
  public void purgeExpiredAccounts() {
    List<User> expired = userRepository.findAllByScheduledDeletionAtLessThanEqual(LocalDateTime.now());
    for (User user : expired) {
      deleteUserAndRelatedData(user);
    }
  }

  private void deleteUserAndRelatedData(User user) {
    highScoreRepository.deleteByUser(user);
    gameRepository.deleteByUser(user);
    userRepository.delete(user);
    userRepository.flush();
  }
}
