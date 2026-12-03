package com.wongsakronDBD.ChangeRequest.domain.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * แผนการดำเนินงาน (Change Plan) + แผนกู้คืนระบบ (Roll Back Plan) + ผลวิเคราะห์ผลกระทบ ของ Emergency แยกรายรอบ
 * เก็บเป็นราย "รอบ" เพื่อไม่ทับประวัติรอบก่อนหน้า — ตารางใหม่ (additive) เฉพาะ Emergency
 */
@Entity
@Table(name = "emergency_plans")
@Getter
@Setter
public class EmergencyPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "emergency_plan_id", updatable = false, nullable = false)
    private UUID emergencyPlanId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequest changeRequest;

    @Column(name = "round", nullable = false)
    private int round;

    // ผลวิเคราะห์ผลกระทบ (อาจกรอกย้อนหลังได้)
    @Column(name = "affected_systems", columnDefinition = "TEXT")
    private String affectedSystems;

    @Column(name = "risks", columnDefinition = "TEXT")
    private String risks;

    @Column(name = "mitigation_measures", columnDefinition = "TEXT")
    private String mitigationMeasures;

    // แผน
    @Column(name = "change_plan_detail", columnDefinition = "TEXT")
    private String changePlanDetail;

    @Column(name = "has_change_plan", nullable = false)
    private boolean hasChangePlan;

    @Column(name = "rollback_plan_detail", columnDefinition = "TEXT")
    private String rollbackPlanDetail;

    @Column(name = "has_rollback_plan", nullable = false)
    private boolean hasRollbackPlan;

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
