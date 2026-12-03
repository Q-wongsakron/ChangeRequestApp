package com.wongsakronDBD.ChangeRequest.domain.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * แผนการดำเนินงาน (Change Plan) + แผนกู้คืนระบบ (Roll Back Plan) ของ Major แยกตามรอบ
 * เก็บเป็นราย "รอบ" (round) เพื่อไม่ทับประวัติรอบก่อนหน้า — ตารางใหม่ (additive)
 */
@Entity
@Table(name = "major_plans")
@Getter
@Setter
public class MajorPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "major_plan_id", updatable = false, nullable = false)
    private UUID majorPlanId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequest changeRequest;

    @Column(name = "round", nullable = false)
    private int round;

    @Column(name = "change_plan_detail", columnDefinition = "TEXT")
    private String changePlanDetail;

    @Column(name = "has_change_plan", nullable = false)
    private boolean hasChangePlan;

    @Column(name = "rollback_plan_detail", columnDefinition = "TEXT")
    private String rollbackPlanDetail;

    @Column(name = "has_rollback_plan", nullable = false)
    private boolean hasRollbackPlan;

    @Column(name = "has_backup_plan", nullable = false)
    private boolean hasBackupPlan;

    @Column(name = "backup_detail", columnDefinition = "TEXT")
    private String backupDetail;

    @Column(name = "other_detail", columnDefinition = "TEXT")
    private String otherDetail;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
    }
}
