package com.notMilanGurung.banana.backend.game;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.notMilanGurung.banana.backend.user.User;

public interface GameRepository extends JpaRepository<Game, UUID>, JpaSpecificationExecutor<Game> {
  Optional<Game> findByIdAndUser_id(UUID gameId, UUID userId);

  @Override
  @EntityGraph(attributePaths = "user")
  List<Game> findAll(Specification<Game> spec, Sort sort);

  @Modifying
  @Query("update Game g set g.active = false where g.user = :user and g.active = true")
  void deactivateAll(@Param("user") User user);

  long countByUser(User user);

  long countByUserAndActiveTrue(User user);

  @Query("select coalesce(max(g.streak), 0) from Game g where g.user = :user")
  int findBestStreakByUser(@Param("user") User user);

  @Modifying
  @Query("delete from Game g where g.user = :user")
  void deleteByUser(@Param("user") User user);
}
