package com.wongsakronDBD.ChangeRequest.domain.dtos.emergency;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** สถานะรวมของ Emergency Change สำหรับหน้าจอ (read model) */
@Getter
@Setter
public class EmergencyStateDto {
    private String changeType;
    private String status;
    private int round;

    private LocalDateTime submittedAt;
    private LocalDateTime implementationStartedAt;
    private LocalDateTime backfillDueAt;
    private String emergencyDeclaredByName;
    private LocalDateTime emergencyDeclaredAt;

    // เป้าหมาย/กำหนดเวลา (คำนวณจาก config)
    private LocalDateTime targetAt;             // submittedAt + 12 ชม.
    private boolean targetOverdue;
    private boolean backfillOverdue;            // เกิน backfillDueAt
    private LocalDate earliestCloseDate;        // วันที่เร็วที่สุดที่ปิดได้ (executed + 3 วันทำการ)

    private List<Assignee> assignees = new ArrayList<>();

    // ผลกระทบ/แผน (รอบล่าสุด)
    private String affectedSystems;
    private String risks;
    private String mitigationMeasures;
    private String changePlanDetail;
    private boolean hasChangePlan;
    private String rollbackPlanDetail;
    private boolean hasRollbackPlan;

    // approval
    private String approvalDecision;
    private String approvalReason;
    private String approvalByName;
    private LocalDateTime approvalAt;
    private Boolean approvalRetroactive;

    // ผลดำเนินการ (รอบล่าสุด)
    private Boolean executionSuccess;
    private String executionFailureReason;
    private String executionNotes;
    private LocalDate executionDate;

    // งานหลังปิด
    private String soReviewByName;
    private LocalDateTime soReviewAt;
    private String soReviewNote;
    private String cmReportByName;
    private LocalDateTime cmReportAt;
    private LocalDateTime requesterNotifiedAt;

    @Getter
    @Setter
    public static class Assignee {
        private String userId;
        private String fullName;
        private String duty;
    }
}
