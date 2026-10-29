package com.wongsakronDBD.ChangeRequest.domain.entities;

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
    private ChangeRequest changeRequestId;

    @Column(name = "affected_systems", columnDefinition = "TEXT")
    private String affectedSystems;

    @Column(name = "risks", columnDefinition = "TEXT")
    private String risks;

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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analyzed_by", nullable = false)
    private User analyzedBy;

    @Column(name = "analyzed_at", nullable = false)
    private LocalDateTime analyzedAt;

    @PrePersist
    protected void OnCreate() {
        this.analyzedAt = LocalDateTime.now();
    }
}
