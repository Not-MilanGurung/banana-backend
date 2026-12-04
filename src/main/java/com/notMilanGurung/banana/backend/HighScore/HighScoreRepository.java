package com.notMilanGurung.banana.backend.HighScore;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.notMilanGurung.banana.backend.game.Difficulty;
import com.notMilanGurung.banana.backend.user.User;

public interface HighScoreRepository extends JpaRepository<HighScore, Long> {
  Optional<HighScore> findByUserAndDifficulty(User user, Difficulty difficulty);
  List<HighScore> findByUser(User user);
  List<HighScore> findTop10ByDifficultyOrderByScoreDesc(Difficulty difficulty);

  @Query("select h from HighScore h join fetch h.user u where h.difficulty = :difficulty and h.score > 0 and u.deletedAt is null order by h.score desc")
  List<HighScore> findTopByDifficultyForActiveUsers(@Param("difficulty") Difficulty difficulty, Pageable pageable);

  @Modifying
  @Query("delete from HighScore h where h.user = :user")
  void deleteByUser(@Param("user") User user);
}