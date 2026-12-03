package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.NotificationResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;

import java.time.LocalDateTime;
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

    /** เหมือน notify(...) แต่กำหนดเวลาที่แจ้งเตือนได้ (ใช้กับ seeder ที่ backdate ข้อมูลย้อนหลัง) */
    void notify(User recipient, ChangeRequest cr, String message, LocalDateTime at);

    /** บันทึกแจ้งเตือนใน transaction แยก (คงอยู่แม้ caller จะ rollback — ใช้ตอนบล็อก/แจ้งเตือน) */
    void notifyIndependent(User recipient, ChangeRequest cr, String message);
}
