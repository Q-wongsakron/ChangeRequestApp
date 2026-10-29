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
    private ChangeRequest changeRequestId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "executed_by", nullable = false)
    private User executedBy;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "success")
    private Boolean success;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "rollback_performed", nullable = false)
    private boolean rollbackPerformed;

    @Column(name = "rollback_notes", columnDefinition = "TEXT")
    private String rollbackNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_by_owner_test_result") // เอ่า nullable ออกก่อนเผื่อยืดหยุ่น
    private TestResult testByOwnerTestResult;

    @Column(name = "test_by_owner_date")
    private LocalDate testByOwnerDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_by_user_test_result", nullable = false)
    private TestResult testByUserTestResult;

    @Column(name = "test_by_user_date")
    private LocalDate testByUserDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "test_security_test_result", nullable = false)
    private TestResult testSecurityTestResult;

    @Column(name = "test_security_date")
    private LocalDate testSecurityDate;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
