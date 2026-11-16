package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.NotificationResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;

import java.util.List;
import java.util.UUID;

public interface NotificationService {

    List<NotificationResponseDto> getForUser(User user);

    // แบบแบ่งหน้า (แจ้งเตือนเยอะได้)
    org.springframework.data.domain.Page<NotificationResponseDto> getForUser(User user, org.springframework.data.domain.Pageable pageable);

    long countUnread(User user);

    NotificationResponseDto markRead(UUID notificationId, User user);

    void markAllRead(User user);

    // สร้างการแจ้งเตือนให้ผู้รับ (ใช้เรียกจาก workflow ต่างๆ)
    void notify(User recipient, ChangeRequest cr, String message);
}
