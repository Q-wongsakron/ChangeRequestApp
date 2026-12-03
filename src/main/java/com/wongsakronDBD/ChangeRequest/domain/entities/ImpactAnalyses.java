package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.SystemCategory;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "impact_analyses")
public class ImpactAnalyses {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "impact_id", updatable = false, nullable = false)
    private UUID impactId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", unique = true)
    private ChangeRequest changeRequest;

    // ประเภทระบบงาน (หน้า 2: Hardware / Application)
    @Enumerated(EnumType.STRING)
    @Column(name = "system_category")
    private SystemCategory systemCategory;

    @Column(name = "affected_systems", columnDefinition = "TEXT")
    private String affectedSystems;

    @Column(name = "risks", columnDefinition = "TEXT")
    private String risks;

    // ผลกระทบที่อาจเกิด (หัวข้อที่ 3 ของการวิเคราะห์ผลกระทบ Major — ISMS-3FM-011)
    @Column(name = "potential_impact", columnDefinition = "TEXT")
    private String potentialImpact;

    @Column(name = "mitigation_measures", columnDefinition = "TEXT")
    private String mitigationMeasures;

    @Column(name = "has_change_plan", nullable = false)
    private boolean hasChangePlan;

    @Column(name = "has_backup_plan", nullable = false)
    private boolean hasBackupPlan;

    @Column(name = "has_rollback_plan", nullable = false)
    private boolean hasRollbackPlan;

    @Column(name = "change_plan_detail", columnDefinition = "TEXT")
    private String changePlanDetail;

    @Column(name = "rollback_plan_detail", columnDefinition = "TEXT")
    private String rollbackPlanDetail;

    // รายละเอียดการสำรองข้อมูล (ติ๊ก "มีการสำรองข้อมูล")
    @Column(name = "backup_detail", columnDefinition = "TEXT")
    private String backupDetail;

    // รายละเอียดช่อง "อื่นๆ"
    @Column(name = "other_detail", columnDefinition = "TEXT")
    private String otherDetail;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analyzed_by", nullable = false)
    private User analyzedBy;

    // วันที่ผู้ดูแลระบบลงนามวิเคราะห์ (analyzedAt)
    @Column(name = "analyzed_at", nullable = false)
    private LocalDateTime analyzedAt;

    // ----- Change Manager ลงนาม (หน้า 2 ตามฟอร์ม) -----
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_note", columnDefinition = "TEXT")
    private String reviewNote;

    @PrePersist
    protected void OnCreate() {
        if (this.analyzedAt == null) this.analyzedAt = LocalDateTime.now();
    }
}
