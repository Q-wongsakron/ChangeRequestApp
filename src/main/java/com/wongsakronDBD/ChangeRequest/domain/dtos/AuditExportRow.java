package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * แถวรายละเอียดแบบเต็มสำหรับ export (Excel) — มากกว่าหน้ารายงานย้อนหลัง
 * รวมข้อมูลผลวิเคราะห์/ผู้ลงนามแต่ละขั้นตอน/วันที่ของแต่ละ step
 */
@Getter
@Setter
public class AuditExportRow {
    private String changeCode;
    private String incidentId;
    private String title;
    private String changeReason;
    private String systemName;
  private Boolean systemInScope;
    private ChangeStatus status;
    private ChangeType changeType;
    private ChangeCategory changeCategory;
    private UrgencyLevel urgency;
    private ImpactLevel impactLevel;
    private String requesterName;
    private String assigneeNames;
    private LocalDateTime createdAt;
    private LocalDateTime submittedAt;
    /** เวลาที่จัดประเภทเสร็จ (transition → SCREENING) */
    private LocalDateTime classifiedAt;
    private LocalDate expectedCompletionDate;
    private LocalDateTime closedAt;

    // ผลวิเคราะห์ผลกระทบ
    private String analyzedByName;
    private LocalDateTime analyzedAt;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String reviewNote;

    // การอนุมัติ (ผู้อนุมัติแต่ละขั้น)
    private String approvalSummary;
    /** เวลาที่อนุมัติ (decidedAt ของ APPROVED ล่าสุด) */
    private LocalDateTime approvedAt;

    // การดำเนินการ
    private String executedByName;
    private LocalDateTime executedAt;

    // ลงนามรับทราบ
    private String acknowledgedByName;
    private LocalDateTime acknowledgedAt;
}
