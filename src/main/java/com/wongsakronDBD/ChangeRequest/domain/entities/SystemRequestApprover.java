package com.wongsakronDBD.ChangeRequest.domain.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * "ผู้อนุมัติคำร้อง" ของแต่ละระบบ — ผู้ที่ admin ผูกไว้กับระบบ (เลือกได้หลายคนต่อระบบ)
 * ใช้กับขั้น "พิจารณารับคำร้องเบื้องต้น" (SUBMITTED) แทน System Owner
 */
@Entity
@Table(name = "system_request_approver",
        uniqueConstraints = @UniqueConstraint(name = "uk_sra_user_system",
                columnNames = {"user_id", "system_id"}),
        indexes = @Index(name = "idx_sra_system", columnList = "system_id"))
@Getter
@Setter
@NoArgsConstructor
public class SystemRequestApprover {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "approver_id", updatable = false, nullable = false)
    private UUID approverId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_id", nullable = false)
    private SystemsOwn system;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
