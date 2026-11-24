package com.wongsakronDBD.ChangeRequest.domain.entities;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "urgency_level")
    private UrgencyLevel urgencyLevel;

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

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    // ระดับความเร่งด่วนที่ผู้ร้องขอระบุไว้ตั้งแต่หน้า 1 (เก็บค่าเดิมไว้)
    // ส่วน urgencyLevel อาจถูกปรับได้โดยผู้ดูแลระบบ/Change Manager ในขั้น classify (หน้า 2)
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
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = ChangeStatus.DRAFT; // รองรับ Progressive Save
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }





}
