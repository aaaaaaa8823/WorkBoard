package com.kind.backend.service.impl;

import com.kind.backend.dto.request.CreateCommentRequest;
import com.kind.backend.dto.request.UpdateCommentRequest;
import com.kind.backend.dto.response.CommentResponse;
import com.kind.backend.model.Comment;
import com.kind.backend.model.Post;
import com.kind.backend.model.User;
import com.kind.backend.repository.CommentRepository;
import com.kind.backend.repository.PostRepository;
import com.kind.backend.repository.UserRepository;
import com.kind.backend.service.CommentService;
import com.kind.backend.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {
    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public CommentResponse create(Long postId, CreateCommentRequest request) {
        User author = currentUser();

        Post post = postRepository.findByIdAndStatus(postId, "ACTIVE")
                .orElseThrow(() -> new RuntimeException("Post not found"));

        String text = request.getBody() == null ? "" : request.getBody().trim();
        if (text.isEmpty()) {
            throw new RuntimeException("Comment body must not be empty");
        }

        User notifyRecipient = null;
        Comment parent = null;

        if (request.getParentId() != null) {
            Comment repliedTo = commentRepository
                    .findByIdAndStatus(request.getParentId(), Comment.ContentStatus.ACTIVE)
                    .orElseThrow(() -> new RuntimeException("Parent comment not found"));

            if (!parent.getPost().getId().equals(postId)) {
                throw new RuntimeException("Parent comment belongs to another post");
            }

            notifyRecipient = repliedTo.getAuthor();
            parent = repliedTo.getParent() != null ? repliedTo.getParent() : repliedTo;
        }

        Comment comment = new Comment();
        comment.setPost(post);
        comment.setAuthor(author);
        comment.setParent(parent);
        comment.setBody(text);
        comment.setStatus(Comment.ContentStatus.ACTIVE);

        Comment saved = commentRepository.save(comment);

        if (notifyRecipient != null) {
            notificationService.notifyCommentReply(notifyRecipient, author, postId, saved.getId());
        }

        return toResponse(saved, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CommentResponse> listByPost(Long postId) {
        postRepository.findByIdAndStatus(postId, "ACTIVE")
                .orElseThrow(() -> new RuntimeException("Post not found"));
        boolean admin = isAdmin(currentUser());

        List<Comment> all = commentRepository.findByPostIdOrderByCreatedAtAsc(postId);

        Set<Long> parentsWithActiveReplies = all.stream()
                .filter(c -> c.getStatus() == Comment.ContentStatus.ACTIVE && c.getParent() != null)
                .map(c -> c.getParent().getId())
                .collect(Collectors.toSet());

        return all.stream()
                .filter(c -> c.getStatus() == Comment.ContentStatus.ACTIVE
                        || parentsWithActiveReplies.contains(c.getId())   // заглушка
                        || (admin && c.getStatus() == Comment.ContentStatus.HIDDEN))
                .map(c -> toResponse(c, admin))
                .toList();
    }

    @Override
    @Transactional
    public CommentResponse update(Long id, UpdateCommentRequest request){
        Comment c = find(id);
        if (!c.getAuthor().getId().equals(currentUser().getId())) {
            throw new RuntimeException("Not allowed to edit this comment");
        }
        if (c.getStatus() != Comment.ContentStatus.ACTIVE) {
            throw new RuntimeException("Comment is not editable");
        }
        String text = request.getBody().trim();
        if (text.isEmpty()) throw new RuntimeException("Comment body must not be empty");
        c.setBody(text);
        c.setEditedAt(LocalDateTime.now());
        return toResponse(c, false);
    }

    @Override
    @Transactional
    public void delete(Long Id) {
        Comment c = find(Id);
        User current = currentUser();
        boolean author = c.getAuthor().getId().equals(current.getId());
        if (!author && !isAdmin(current)) throw new RuntimeException("Not allowed to delete this comment");
        if (c.getStatus() == Comment.ContentStatus.DELETED) throw new RuntimeException("Comment already deleted");
        if (!isAdmin(current) && c.getStatus() != Comment.ContentStatus.ACTIVE) {
            throw new RuntimeException("Not allowed to delete this comment");
        }
        c.setStatus(Comment.ContentStatus.DELETED);
    }

    @Override
    @Transactional
    public void hide(Long id) {
        assertAdmin();
        Comment c = find(id);
        if (c.getStatus() != Comment.ContentStatus.ACTIVE) throw new RuntimeException("Only active comment can be hidden");
        c.setStatus(Comment.ContentStatus.HIDDEN);
    }

    @Override
    @Transactional
    public void restore(Long id) {
        assertAdmin();
        Comment c = find(id);
        if (c.getStatus() != Comment.ContentStatus.HIDDEN) throw new RuntimeException("Only hidden comment can be restored");
        c.setStatus(Comment.ContentStatus.ACTIVE);
    }


    private void assertCanModify(Comment comment) {
        User current = currentUser();
        boolean author = comment.getAuthor().getId().equals(current.getId());
        boolean admin = "ADMIN".equalsIgnoreCase(current.getRole())
                || "admin".equalsIgnoreCase(current.getRole());

        if (!author && !admin) {
            throw new RuntimeException("Not allowed to delete this comment");
        }
    }

    private User currentUser(){
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
    }

    private void assertAdmin() {
        if (!isAdmin(currentUser())) throw new RuntimeException("Only admin allowed");
    }

    private boolean isAdmin(User u) {
        return u.getRole() != null && "ADMIN".equalsIgnoreCase(u.getRole());
    }

    private Comment find(Long id) {
        return commentRepository.findById(id).orElseThrow(() -> new RuntimeException("Comment not found"));
    }

    private CommentResponse toResponse(Comment c, boolean admin) {
        boolean visible = c.getStatus() == Comment.ContentStatus.ACTIVE
                || (admin && c.getStatus() == Comment.ContentStatus.HIDDEN);

        return new CommentResponse(
                c.getId(),
                c.getPost().getId(),
                visible ? c.getBody() : null,
                c.getStatus().name(),
                visible ? c.getAuthor().getId() : null,
                visible ? c.getAuthor().getUsername() : null,
                c.getCreatedAt(),
                c.getParent() != null ? c.getParent().getId() : null,
                c.getEditedAt() != null
        );
    }

}
