package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardAckStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * แบบบันทึกรายการเปลี่ยนแปลง (Standard Change) + แบบบันทึกแผนกู้คืนระบบ — ISMS-3FM-012
 * 1:1 กับ ChangeRequest (เฉพาะ CR ที่เป็น Standard)
 * ผู้กรอก/ผู้ดำเนินการเปลี่ยนแปลง = ผู้ร้องขอ (requester) ; ไม่มีขั้นอนุมัติ มีแค่ "รับทราบ"
 */
@Entity
@Table(name = "standard_change_records")
@Getter
@Setter
public class StandardChangeRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "standard_record_id", updatable = false, nullable = false)
    private UUID standardRecordId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "change_request_id", nullable = false, unique = true)
    private ChangeRequest changeRequest;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_status", nullable = false, length = 20)
    private StandardRecordStatus recordStatus = StandardRecordStatus.IN_PROGRESS;

    // ผู้ดำเนินการเปลี่ยนแปลง (ผู้ร้องขอ) — เก็บไว้เป็นลายลักษณ์อักษร ; lock หลังรับทราบ
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "operator_id")
    private User operator;

    @Column(name = "operator_at")
    private LocalDateTime operatorAt;

    // ----- ส่วนหลัก (บังคับ) -----
    @Column(name = "steps", columnDefinition = "TEXT")
    private String steps;              // ขั้นตอนแนวทางการดำเนินการ

    @Column(name = "result_detail", columnDefinition = "TEXT")
    private String resultDetail;       // ผลการดำเนินงาน

    @Enumerated(EnumType.STRING)
    @Column(name = "test_result", length = 20)
    private TestResult testResult;     // PASSED / FAILED (UI จำกัด 2 ค่านี้)

    @Column(name = "test_fail_reason", columnDefinition = "TEXT")
    private String testFailReason;

    @Column(name = "tester_name")
    private String testerName;

    // ----- ส่วนกู้คืนระบบ (ใช้เมื่อ hasRollback) -----
    @Column(name = "has_rollback", nullable = false)
    private boolean hasRollback = false;

    @Column(name = "rollback_reason", columnDefinition = "TEXT")
    private String rollbackReason;

    @Column(name = "rollback_steps", columnDefinition = "TEXT")
    private String rollbackSteps;

    @Column(name = "rollback_result", columnDefinition = "TEXT")
    private String rollbackResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "rollback_test_result", length = 20)
    private TestResult rollbackTestResult;

    @Column(name = "rollback_test_fail_reason", columnDefinition = "TEXT")
    private String rollbackTestFailReason;

    @Column(name = "rollback_tester")
    private String rollbackTester;

    // ----- การรับทราบ (System Owner สายตรง / Change Manager) -----
    @Enumerated(EnumType.STRING)
    @Column(name = "ack_status", nullable = false, length = 20)
    private StandardAckStatus ackStatus = StandardAckStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acknowledged_by")
    private User acknowledgedBy;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
