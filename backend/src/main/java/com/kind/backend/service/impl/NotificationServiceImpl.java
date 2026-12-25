package com.kind.backend.service.impl;

import com.kind.backend.dto.response.NotificationResponse;
import com.kind.backend.model.Notification;
import com.kind.backend.model.User;
import com.kind.backend.repository.NotificationRepository;
import com.kind.backend.repository.UserRepository;
import com.kind.backend.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        return userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType().name(),
                n.getTitle(),
                n.getBody(),
                n.getEntityType() != null ? n.getEntityType().name() : null,
                n.getEntityId(),
                n.getReadAt() != null,
                n.getCreatedAt()
        );
    }

    private void save(User recipient, Notification.Type type, String title, String body, Notification.EntityType entityType, Long entityId){

        if(recipient == null) return;

        Notification n = new Notification();
        n.setUser(recipient);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setEntityType(entityType);
        n.setEntityId(entityId);
        n.setReadAt(null);
        notificationRepository.save(n);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponse> listMy(){
      User me = currentUser();

      return notificationRepository.findByUserIdOrderByCreatedAtDesc(me.getId())
              .stream()
              .map(this::toResponse)
              .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByUserIdAndReadAtIsNull(currentUser().getId());
    }

    @Override
    @Transactional
    public void markRead(Long id) {
        User me = currentUser();
        Notification n = notificationRepository.findByIdAndUserId(id, me.getId())
                .orElseThrow(() -> new RuntimeException("Notification not found"));
        if (n.getReadAt() == null) {
            n.setReadAt(LocalDateTime.now());
            notificationRepository.save(n);
        }
    }

    @Override
    @Transactional
    public void markAllRead() {
        User me = currentUser();
        List<Notification> unread =
                notificationRepository.findByUserIdAndReadAtIsNull(me.getId());
        LocalDateTime now = LocalDateTime.now();
        for (Notification n : unread) {
            n.setReadAt(now);
        }
        notificationRepository.saveAll(unread);
    }

    @Override
    @Transactional
    public void notifyCommentReply(User recipient, User actor, Long postId, Long commentId) {
        if (recipient.getId().equals(actor.getId())) {
            return;
        }
        save(
                recipient,
                Notification.Type.COMMENT_REPLY,
                "New reply to your comment",
                actor.getUsername() + " replied to your comment",
                Notification.EntityType.COMMENT,
                commentId
        );
    }

    @Override
    @Transactional
    public void notifyContentHidden(User recipient, String entityType, Long entityId, String preview) {
        Notification.EntityType et = Notification.EntityType.valueOf(entityType);
        save(
                recipient,
                Notification.Type.CONTENT_HIDDEN,
                "Your content was hidden",
                preview != null ? preview : "A moderator hid your content",
                et,
                entityId
        );
    }

    @Override
    @Transactional
    public void notifyContentDeleted(User recipient, String entityType, Long entityId, String preview) {
        Notification.EntityType et = Notification.EntityType.valueOf(entityType);
        save(
                recipient,
                Notification.Type.CONTENT_DELETED,
                "Your content was deleted",
                preview != null ? preview : "A moderator deleted your content",
                et,
                entityId
        );
    }

    @Override
    @Transactional
    public void notifyUserBlocked(User recipient) {
        save(
                recipient,
                Notification.Type.USER_BLOCKED,
                "Account blocked",
                "An administrator has blocked your account",
                Notification.EntityType.USER,
                recipient.getId()
        );
    }

    @Override
    @Transactional
    public void notifyUserUnblocked(User recipient) {
        save(
                recipient,
                Notification.Type.USER_UNBLOCKED,
                "Account unblocked",
                "An administrator has unblocked your account",
                Notification.EntityType.USER,
                recipient.getId()
        );
    }


}

