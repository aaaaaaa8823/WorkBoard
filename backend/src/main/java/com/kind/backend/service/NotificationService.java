package com.kind.backend.service;

import com.kind.backend.dto.response.NotificationResponse;
import com.kind.backend.model.User;

import java.util.List;

public interface NotificationService {
    List<NotificationResponse> listMy();

    long unreadCount();

    void markRead(Long id);

    void markAllRead();

    //внутренние методы вызывают comment service и админ
    void notifyCommentReply(User recipient, User actor, Long postId, Long commentId);

    void notifyContentHidden(User recipient, String entityType, Long entityId, String preview);

    void notifyContentDeleted(User recipient, String entityType, Long entityId, String preview);

    void notifyUserBlocked(User recipient);

    void notifyUserUnblocked(User recipient);
}
