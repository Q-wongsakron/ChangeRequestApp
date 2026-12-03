package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "execution_results")
public class ExecutionResults {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "execution_result_id", nullable = false, updatable = false)
    private UUID executionResultId;

    @ManyToOne(fetch = FetchType.LAZY)  // ดำเนินการแล้ว fail ลองใหม่ได้หลายรอบ ไหม?
    @JoinColumn(name = "change_request_id", nullable = false)
    private ChangeRequest changeRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "executed_by", nullable = false)
    private User executedBy;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    // วันที่ดำเนินการ (LocalDate) สำหรับช่อง "ดำเนินการโดย ... วันที่ ..."
    @Column(name = "execution_date")
    private LocalDate executionDate;

    @Column(name = "success")
    private Boolean success;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "rollback_performed", nullable = false)
    private Boolean rollbackPerformed;

    @Column(name = "rollback_notes", columnDefinition = "TEXT")
    private String rollbackNotes;

    // ----- เจ้าของระบบ -----
    @Column(name = "test_by_owner_performed")
    private Boolean testByOwnerPerformed;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_by_owner_test_result")
    private TestResult testByOwnerTestResult;

    @Column(name = "test_by_owner_date")
    private LocalDate testByOwnerDate;

    // ----- ผู้ใช้ -----
    @Column(name = "test_by_user_performed")
    private Boolean testByUserPerformed;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_by_user_test_result")
    private TestResult testByUserTestResult;

    @Column(name = "test_by_user_date")
    private LocalDate testByUserDate;

    // ----- Security -----
    @Column(name = "test_security_performed")
    private Boolean testSecurityPerformed;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_security_test_result")
    private TestResult testSecurityTestResult;

    @Column(name = "test_security_date")
    private LocalDate testSecurityDate;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /** เลขรอบของ Major (ดำเนินการครั้งที่เท่าไร) — additive, Minor/Standard ปล่อยว่างได้ */
    @Column(name = "round")
    private Integer round;

    // ----- ผู้ทำการทดสอบ + ข้อความเงื่อนไข (กรณี "ผ่านแบบมีเงื่อนไข") สำหรับแบบฟอร์ม ISMS-3FM-011 -----
    @Column(name = "test_by_owner_tester_name", length = 150)
    private String testByOwnerTesterName;

    @Column(name = "test_by_owner_condition", columnDefinition = "TEXT")
    private String testByOwnerCondition;

    @Column(name = "test_by_user_tester_name", length = 150)
    private String testByUserTesterName;

    @Column(name = "test_by_user_condition", columnDefinition = "TEXT")
    private String testByUserCondition;

    @Column(name = "test_security_tester_name", length = 150)
    private String testSecurityTesterName;

    @Column(name = "test_security_condition", columnDefinition = "TEXT")
    private String testSecurityCondition;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
