package com.kind.backend.repository;

import com.kind.backend.model.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {
    Optional<Post> findByIdAndStatus(Long id, String status);

    List<Post> findTop10ByStatusOrderByCreatedAtDesc(String status);

    @Query("""

            select p from Post p
    where p.status = 'ACTIVE'
      and p.publication = 'PUBLISHED'
      and p.space = :space
      and (:departmentId is null or p.department.id = :departmentId)
      and (:type is null or p.type = :type)
      and (
            :search is null or :search = ''
            or lower(p.title) like lower(concat('%', :search, '%'))
            or lower(p.body) like lower(concat('%', :search, '%'))
          )
    order by p.createdAt desc
    """)
    List<Post> findFeed(
            @Param("space") String space,
            @Param("departmentId") Long departmentId,
            @Param("type") String type,
            @Param("search") String search
    );
}