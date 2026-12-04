package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.NotificationResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.Notifications;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.NotificationRepository;
import com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationDispatchService;
import com.wongsakronDBD.ChangeRequest.services.NotificationService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationDispatchService notificationDispatchService;

    public NotificationServiceImpl(NotificationRepository notificationRepository,
                                   NotificationDispatchService notificationDispatchService) {
        this.notificationRepository = notificationRepository;
        this.notificationDispatchService = notificationDispatchService;
    }

    @Override
    public List<NotificationResponseDto> getForUser(User user) {
        return notificationRepository.findMine(user).stream().map(this::toDto).toList();
    }

    @Override
    public org.springframework.data.domain.Page<NotificationResponseDto> getForUser(
            User user, org.springframework.data.domain.Pageable pageable) {
        return notificationRepository.findMine(user, pageable).map(this::toDto);
    }

    @Override
    public long countUnread(User user) {
        return notificationRepository.countUnread(user);
    }

    @Override
    public NotificationResponseDto markRead(UUID notificationId, User user) {
        Notifications notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new RuntimeException("ไม่พบการแจ้งเตือนนี้"));
        if (!notification.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("การแจ้งเตือนนี้ไม่ใช่ของคุณ");
        }
        notification.setIsRead(Boolean.TRUE);
        return toDto(notificationRepository.save(notification));
    }

    @Override
    public void markAllRead(User user) {
        List<Notifications> unread = notificationRepository.findUnread(user);
        unread.forEach(n -> n.setIsRead(Boolean.TRUE));
        notificationRepository.saveAll(unread);
    }

    @Override
    public void notify(User recipient, ChangeRequest cr, String message) {
        notify(recipient, cr, message, java.time.LocalDateTime.now());
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void notifyIndependent(User recipient, ChangeRequest cr, String message) {
        notify(recipient, cr, message, java.time.LocalDateTime.now());
    }

    @Override
    public void notify(User recipient, ChangeRequest cr, String message, java.time.LocalDateTime at) {
        if (recipient == null || cr == null || message == null || message.isBlank()) {
            return;
        }
        // ไม่แจ้งเตือนผู้ดูแลระบบ (ADMIN) — admin ดูได้ทุกอย่างแต่ไม่ต้องรับ notification
        if (recipient.getRoles() != null && recipient.getRoles().stream()
                .anyMatch(r -> r.getRole() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role.ADMIN)) {
            return;
        }
        Notifications notification = new Notifications();
        notification.setUser(recipient);
        notification.setChangeRequest(cr);
        notification.setMessage(message);
        notification.setIsRead(Boolean.FALSE);
        notification.setCreatedAt(at != null ? at : java.time.LocalDateTime.now());
        notificationRepository.save(notification);

        // กระจายไปช่องทางภายนอก (Email/LINE/Telegram/Discord) ตามที่ผู้ดูแลเปิดใช้งาน
        // ส่งเฉพาะแจ้งเตือน "เวลาจริง" — ข้ามการ seed ย้อนหลัง (at เก่ากว่า 10 นาที) เพื่อไม่ให้ยิงช่องทางจริงตอน seed
        if (at == null || at.isAfter(java.time.LocalDateTime.now().minusMinutes(10))) {
            try {
                notificationDispatchService.dispatch(recipient, message);
            } catch (Exception ex) {
                // DispatchService จัดการ log ต่อช่องทางไว้แล้ว; กันไว้เผื่อ unexpected
            }
        }
    }

    private NotificationResponseDto toDto(Notifications entity) {
        NotificationResponseDto dto = new NotificationResponseDto();
        dto.setNotificationId(entity.getNotificationId());
        dto.setMessage(entity.getMessage());
        dto.setIsRead(entity.getIsRead());
        dto.setCreatedAt(entity.getCreatedAt());
        if (entity.getChangeRequest() != null) {
            dto.setChangeRequestId(entity.getChangeRequest().getChangeId());
            dto.setChangeCode(entity.getChangeRequest().getChangeCode());
        }
        return dto;
    }
}
