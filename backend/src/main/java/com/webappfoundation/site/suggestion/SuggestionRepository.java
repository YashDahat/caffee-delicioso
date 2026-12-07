package com.webappfoundation.site.suggestion;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface SuggestionRepository extends JpaRepository<Suggestion, Long> {

    List<Suggestion> findByUserIdOrderByCreatedAtDesc(Integer userId);

    List<Suggestion> findByShowPublicTrueAndStatusInOrderByUpdatedAtDesc(Collection<SuggestionStatus> statuses);

    List<Suggestion> findAllByOrderByCreatedAtDesc();

    long countByUserIdAndCreatedAtAfter(Integer userId, Instant after);

    boolean existsByUserId(Integer userId);
}
