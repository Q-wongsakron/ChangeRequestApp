package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCodePrefix;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.InitialDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RejectedStage;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "change_requests", indexes = {
        @Index(name = "idx_cr_created_at", columnList = "created_at"),
        @Index(name = "idx_cr_status", columnList = "status"),
        @Index(name = "idx_cr_system_id", columnList = "system_id"),
        @Index(name = "idx_cr_change_category", columnList = "change_category")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "change_id", updatable = false, nullable = false)
    private UUID changeId;

    // กันการแก้ไขพร้อมกัน (optimistic locking)
    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "change_code", length = 30, unique = true)
    private String changeCode;

    // รหัสสำหรับรายงานรายเดือน (CHS/CHN-YYMM-NNN) — เขียนครั้งเดียวตอนสร้างคำร้อง
    @Column(name = "monthly_report_code", length = 30)
    private String monthlyReportCode;

    // คำนำหน้ารหัส 3 ตัวแรกที่ผู้ร้องขอเลือก (CHI/CHS/CHN/CHM) — ใช้เป็น prefix ของ change_code เท่านั้น
    @Enumerated(EnumType.STRING)
    @Column(name = "change_code_prefix", length = 3)
    private ChangeCodePrefix codePrefix;

    // เลขอ้างอิงเหตุการณ์ (Incident ID) สำหรับกรอกในแบบฟอร์ม ISMS-3FM-011
    @Column(name = "incident_id", length = 50)
    private String incidentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    // system
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_id")
    private SystemsOwn system;

    // ระดับความเร่งด่วนที่ "System Owner" พิจารณา (ค่าทางการ ใช้ขับเคลื่อน workflow/แสดงผล)
    // NOTE: คงชื่อคอลัมน์เดิม urgency_level เพื่อไม่ให้ข้อมูลเก่าหาย (ค่าเดิม = ความเร่งด่วนทางการ)
    @Enumerated(EnumType.STRING)
    @Column(name = "urgency_level")
    private UrgencyLevel systemOwnerUrgency;

    @Column(name = "expected_completion_date")
    private LocalDate expectedCompletionData;

    @Column(name = "change_details", columnDefinition = "TEXT")
    private String changeDetails;

    // เหตุผลการเปลี่ยนแปลง (ฟอร์มหน้า 1: "รายละเอียด พร้อมด้วยเหตุผล")
    @Column(name = "change_reason", columnDefinition = "TEXT")
    private String changeReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_type")
    private ChangeType changeType;

    // ประเภทการเปลี่ยนแปลง (Hardware/Application) ที่ "ผู้ร้องขอ" เลือกตั้งแต่เปิดคำร้อง — ใช้กำหนดเส้นทาง System Owner
    @Enumerated(EnumType.STRING)
    @Column(name = "change_category")
    private ChangeCategory changeCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "impact_level")
    private ImpactLevel impactLevel;

    // true เมื่อ classify เป็น MAJOR/EMERGENCY → ขั้นอนุมัติต้องทำโดย CAB ไม่ใช่ Service Owner
    @Column(name = "requires_cab_approval")
    private Boolean requiresCabApproval = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ChangeStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_edited_by")
    private User lastEditedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acknowledged_by")
    private User acknowledgedBy;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    // ประกาศ "มีเอกสาร/หลักฐานที่แนบ" ตอนลงนามรับทราบ (ดีฟอลต์ = ไม่มี = false)
    @Column(name = "has_execution_result_evidence")
    private Boolean executionResultEvidence = false;

    @Column(name = "has_test_result_evidence")
    private Boolean testResultEvidence = false;

    // ----- พิจารณารับคำร้องเบื้องต้น (Initial Approval) — stage ใหม่หลัง SUBMITTED -----
    // NULL = คำร้องเก่า (ถือว่าผ่านแล้ว) ; คำร้องใหม่ตั้ง PENDING ตอน submit
    @Enumerated(EnumType.STRING)
    @Column(name = "initial_decision", length = 16)
    private InitialDecision initialDecision;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "initial_decided_by")
    private User initialDecidedBy;

    @Column(name = "initial_decided_at")
    private LocalDateTime initialDecidedAt;

    @Column(name = "initial_decision_note", columnDefinition = "TEXT")
    private String initialDecisionNote;

    // ขั้นตอนที่ถูกปฏิเสธ (INITIAL = ปฏิเสธตั้งแต่ขั้นพิจารณารับคำร้อง)
    @Enumerated(EnumType.STRING)
    @Column(name = "rejected_stage", length = 16)
    private RejectedStage rejectedStage;

    // Standard (Pre-Approved): ดำเนินการได้ทันที ไม่ต้องผ่านขั้นอนุมัติ
    @Column(name = "standard_pre_approved", nullable = false, columnDefinition = "boolean default false")
    private boolean standardPreApproved = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    // ===== Emergency Change (ISMS 2569-V1.0) — additive, nullable ทั้งหมด =====
    @Column(name = "implementation_started_at")
    private LocalDateTime implementationStartedAt;

    @Column(name = "backfill_due_at")
    private LocalDateTime backfillDueAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "emergency_declared_by")
    private User emergencyDeclaredBy;

    @Column(name = "emergency_declared_at")
    private LocalDateTime emergencyDeclaredAt;

    // post-review หลังปิด (ทำขนาน 3 งาน)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "so_review_by")
    private User soReviewBy;

    @Column(name = "so_review_at")
    private LocalDateTime soReviewAt;

    @Column(name = "so_review_note", columnDefinition = "TEXT")
    private String soReviewNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cm_report_by")
    private User cmReportBy;

    @Column(name = "cm_report_at")
    private LocalDateTime cmReportAt;

    @Column(name = "requester_notified_at")
    private LocalDateTime requesterNotifiedAt;

    // ระดับความเร่งด่วนที่ "ผู้ร้องขอ" ระบุไว้ตั้งแต่หน้า 1 (แสดงในฟอร์ม ส่วน ก) — ไม่ถูกแก้ทับ
    @Enumerated(EnumType.STRING)
    @Column(name = "requester_urgency")
    private UrgencyLevel requesterUrgency;

    // กรณีผู้ร้องขอเป็นบุคคลภายนอก (Phase 1): เก็บข้อมูลผู้ร้องไว้ในคำร้องเอง
    // และต้องมี "ผู้ดูแลระบบ จนท. DBD" (sponsorSystemAdmin) ลงนามกำกับก่อน submit ได้
    @Column(name = "external_requester")
    private Boolean externalRequester = false;

    @Column(name = "external_requester_name", length = 150)
    private String externalRequesterName;

    @Column(name = "external_requester_position", length = 150)
    private String externalRequesterPosition;

    @Column(name = "external_requester_phone", length = 50)
    private String externalRequesterPhone;

    @Column(name = "external_requester_email", length = 150)
    private String externalRequesterEmail;

    @Column(name = "external_requester_department", length = 150)
    private String externalRequesterDepartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sponsor_system_admin_id")
    private User sponsorSystemAdmin;

    @Column(name = "sponsor_signed_at")
    private LocalDateTime sponsorSignedAt;

    // การจัดประชุมสรุปผล (หน้า 3)
    @OneToOne(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private ChangeMeeting meeting;

    // relation ย้อนกลับไป พิจารณาอาจจะเอา cascade ออก
    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StatusHistory> statusHistories = new ArrayList<>();

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Approvals> approvals = new ArrayList<>();

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ExecutionResults> executionResults = new ArrayList<>();

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Attachments> attachments = new ArrayList<>();

    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RollbackRequest> rollbackRequests = new ArrayList<>();


    @OneToMany(mappedBy = "changeRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ChangeRequestAssignee> changeRequestAssignees = new ArrayList<>();


    @OneToOne(mappedBy = "changeRequest")
    private ImpactAnalyses impactAnalysis;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();   // seeder สามารถกำหนดย้อนหลังได้
        }
        if (this.updatedAt == null) {
            this.updatedAt = this.createdAt;
        }
        if (this.status == null) {
            this.status = ChangeStatus.DRAFT; // รองรับ Progressive Save
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }





}
