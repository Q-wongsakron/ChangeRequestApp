package com.wongsakronDBD.ChangeRequest.domain.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ฉบับร่าง (draft) ของฟอร์มใน modal — บันทึกไว้ก่อนกดส่ง
 * แยกตามคำร้อง + ขั้นตอน (step) + ผู้ใช้ เพื่อไม่ให้ร่างของแต่ละคนทับกัน
 */
@Entity
@Table(name = "form_drafts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"change_request_id", "step_key", "user_id"}))
@Getter
@Setter
public class FormDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "draft_id", updatable = false, nullable = false)
    private UUID draftId;

    @Column(name = "change_request_id", nullable = false)
    private UUID changeRequestId;

    @Column(name = "step_key", nullable = false, length = 60)
    private String stepKey;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "payload", columnDefinition = "text")
    private String payload;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }
}
