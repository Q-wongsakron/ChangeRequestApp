package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * การมอบหมาย System Owner ให้ดูแล (ระบบ + สาย/Hardware-Application)
 * - ใช้ role SYSTEM_OWNER เดิม (ไม่สร้าง role ใหม่)
 * - 1 user มีได้หลาย record / 1 ระบบต่อ 1 สาย มีได้หลายคน
 */
@Entity
@Table(name = "system_owner_assignment",
        uniqueConstraints = @UniqueConstraint(name = "uk_soa_user_system_type",
                columnNames = {"user_id", "system_id", "ownership_type"}),
        indexes = @Index(name = "idx_soa_system_type", columnList = "system_id, ownership_type"))
@Getter
@Setter
public class SystemOwnerAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "assignment_id", updatable = false, nullable = false)
    private UUID assignmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_id", nullable = false)
    private SystemsOwn system;

    @Enumerated(EnumType.STRING)
    @Column(name = "ownership_type", nullable = false, length = 16)
    private ChangeCategory ownershipType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
