package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** สถานะรวมของ Major Change สำหรับหน้าจอ (read model) */
@Getter
@Setter
public class MajorStateDto {
    private String changeType;
    private String status;

    // ขั้น 1 — ประชุม
    private LocalDate meetingDate;
    private LocalTime meetingTime;
    private String location;
    private String cabAttendees;
    private String agenda;
    private String minutes;
    private String resolution;

    // ขั้น 2 — วิเคราะห์ผลกระทบ 4 หัวข้อ
    private String systemCategory;
    private String affectedSystems;
    private String risks;
    private String potentialImpact;
    private String mitigationMeasures;

    // ผู้รับผิดชอบ
    private List<Assignee> assignees = new ArrayList<>();

    // ขั้น 4 — แผน
    private String changePlanDetail;
    private boolean hasChangePlan;
    private String rollbackPlanDetail;
    private boolean hasRollbackPlan;
    private boolean hasBackupPlan;
    private String backupDetail;
    private String otherDetail;

    // ขั้น 5 — มติ CAB รายคน
    private List<CabDecision> cabDecisions = new ArrayList<>();

    // ขั้น 4 — แผนรายรอบ (ประวัติทุกรอบ)
    private int round;
    private List<Plan> plans = new ArrayList<>();

    // ขั้น 6-7 — ผลดำเนินการ
    private Boolean executionSuccess;
    private String executionFailureReason;
    private Boolean rollbackPerformed;
    private String executionNotes;
    private LocalDate executionDate;
    private Integer executionRound;

    @Getter
    @Setter
    public static class Plan {
        private int round;
        private String changePlanDetail;
        private String rollbackPlanDetail;
        private boolean hasChangePlan;
        private boolean hasRollbackPlan;
        private LocalDateTime createdAt;
    }

    @Getter
    @Setter
    public static class Assignee {
        private String userId;
        private String fullName;
        private String duty;
    }

    @Getter
    @Setter
    public static class CabDecision {
        private String approverName;
        private String decision;
        private String reason;
        private Integer round;
        private LocalDateTime decidedAt;
    }
}
