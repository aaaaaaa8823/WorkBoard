package com.kind.backend.repository;

import com.kind.backend.model.Comment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    Optional<Comment> findByIdAndStatus(Long id, Comment.ContentStatus status);

    long countByPostIdAndStatus(Long postId, Comment.ContentStatus status);

    @EntityGraph(attributePaths = {"author"})
    List<Comment> findByPostIdOrderByCreatedAtAsc(Long postId);

    // лучше явно только ACTIVE для обычной ленты комментов:
    @EntityGraph(attributePaths = {"author"})
    List<Comment> findByPostIdAndStatusOrderByCreatedAtAsc(Long postId, Comment.ContentStatus status);
}
