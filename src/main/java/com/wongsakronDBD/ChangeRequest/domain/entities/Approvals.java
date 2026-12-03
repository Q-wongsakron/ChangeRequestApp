package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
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
@Table(name = "approvals")
public class Approvals {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "approval_id", nullable = false, updatable = false)
    private UUID approvalId;

    @ManyToOne(fetch = FetchType.LAZY) //อนุมัติได้หลายรอบ/หลายคน
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequest changeRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approver_id", nullable = false)
    private User approver;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_decision") // เอา nullable ออก
    private ApprovalDecision decision;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    /** เลขรอบของ Major (มติ CAB ครั้งที่เท่าไร) — additive, Minor/Standard ปล่อยว่างได้ */
    @Column(name = "round")
    private Integer round;

    /** Emergency: อนุมัติย้อนหลังหรือไม่ (เวลาอนุมัติ > เวลาเริ่มดำเนินการ) — additive, nullable */
    @Column(name = "retroactive")
    private Boolean retroactive;

    @Column(name = "decided_at", nullable = false)
    private LocalDateTime decidedAt;

    @PrePersist
    protected void OnCreate () {
        if (this.decidedAt == null) this.decidedAt = LocalDateTime.now();
    }


}
