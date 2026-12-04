package com.notMilanGurung.banana.backend.user;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
  Optional<User> findByUsername(String username);
  Optional<User> findByEmail(String email);
  List<User> findTop10ByOrderByHighScoreDesc();
  List<User> findAllByScheduledDeletionAtLessThanEqual(LocalDateTime cutoff);
}
