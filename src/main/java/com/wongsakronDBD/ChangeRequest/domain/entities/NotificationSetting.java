package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.NotificationChannel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * การตั้งค่าช่องทางแจ้งเตือนภายนอก (Email/LINE/Telegram/Discord)
 * เก็บ config เป็น JSON (รายละเอียดต่างกันตามช่องทาง) — จัดการผ่านหน้าผู้ดูแลระบบ
 */
@Entity
@Table(name = "notification_settings")
@Getter
@Setter
public class NotificationSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, unique = true, length = 30)
    private NotificationChannel channel;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = false;

    @Column(name = "config_json", columnDefinition = "text")
    private String configJson;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void touch() {
        this.updatedAt = LocalDateTime.now();
    }
}
