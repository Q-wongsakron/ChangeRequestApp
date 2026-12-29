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
import java.util.List;
import java.util.UUID;

@Getter
@Setter
public class ChangeRequestResponseDto {

    private UUID changeId;
    private String changeCode;
    private String monthlyReportCode;
    private String incidentId;
    private String changeDetails;
    private String changeReason;
    /** ค่าความเร่งด่วนที่มีผลใช้จริง = systemOwnerUrgency ?? requesterUrgency (ใช้แสดง/กรอง) */
    private UrgencyLevel urgency;
    /** ความเร่งด่วนที่ผู้ยื่นคำขอระบุตอนยื่น (ฟอร์ม ส่วน ก) */
    private UrgencyLevel requesterUrgency;
    /** ความเร่งด่วนที่ System Owner พิจารณา (ค่าทางการ; ฟอร์ม ส่วน ข) */
    private UrgencyLevel systemOwnerUrgency;
    private ImpactLevel impactLevel;
    private ChangeType changeType;
    private ChangeCategory changeCategory;
    /** คำนำหน้ารหัส 3 ตัวแรกที่ผู้ร้องขอเลือก (CHI/CHS/CHN/CHM) */
    private String codePrefix;
    private ChangeStatus status;
    private Boolean requiresCabApproval;

    private String requesterName;
    private String systemName;
    private String assigneeName;
    private List<String> assignees;
    // รายละเอียดผู้รับผิดชอบ (ชื่อ + หน้าที่)
    private List<AssigneeInfoDto> assigneeDetails;

    // ผู้ร้องขอเป็นบุคคลภายนอก (ฟอร์มหน้า 1)
    private Boolean externalRequester;
    private String externalRequesterName;
    private String externalRequesterPosition;
    private String externalRequesterPhone;
    private String externalRequesterEmail;
    private String externalRequesterDepartment;
    private String sponsorSystemAdminName;
    private LocalDateTime sponsorSignedAt;

    private String acknowledgedByName;
    private String acknowledgedByPosition;
    private LocalDateTime acknowledgedAt;
    /** ประกาศตอนลงนามรับทราบ: มีเอกสาร/หลักฐาน "ผลการดำเนินงาน" แนบ */
    private Boolean executionResultEvidence;
    /** ประกาศตอนลงนามรับทราบ: มีเอกสาร/หลักฐาน "ผลการทดสอบระบบ" แนบ */
    private Boolean testResultEvidence;

    private LocalDate expectedCompletionDate;
    private LocalDateTime createdAt;
    private LocalDateTime submittedAt;

    // ----- สิทธิ์ของ "ผู้ใช้ที่เรียกดู" สำหรับคำร้องนี้ (คำนวณฝั่ง backend เพื่อให้ UI ตรงกับสิทธิ์จริง) -----
    private Boolean assignedToMe;
    private Boolean canSubmit;
    private Boolean canEditDraft;
    /** ADMIN: แก้ไขข้อมูลคำร้องได้ทุกสถานะ */
    private Boolean canEditAny;
    private Boolean canCancel;
    private Boolean canResubmit;
    private Boolean canAnalyze;
    private Boolean canReview;
    private Boolean canApprove;
    private Boolean canExecute;
    /** แก้ไขผลการดำเนินงานได้ (Assignee/ADMIN) ตราบใดที่ยังไม่ปิดคำร้อง */
    private Boolean canEditExecution;
    private Boolean canClose;
    private Boolean canMonitorLog;
    private Boolean canMonitorIssue;
    private Boolean canRetry;
    private Boolean canRollback;
    private Boolean canAcknowledge;

    // ----- พิจารณารับคำร้องเบื้องต้น -----
    private com.wongsakronDBD.ChangeRequest.domain.entities.enums.InitialDecision initialDecision;
    private com.wongsakronDBD.ChangeRequest.domain.entities.enums.RejectedStage rejectedStage;
    private String initialDecisionNote;
    private String initialDecidedByName;
    private LocalDateTime initialDecidedAt;
    private Boolean canInitialDecide;

    // ----- Standard (Pre-Approved) -----
    private Boolean standardPreApproved;
    private String standardRecordStatus;
    private Boolean canClaimStandard;
    private Boolean canEditStandard;
    private Boolean canSubmitStandardAck;
    private Boolean canAcknowledgeStandard;
    /** true เมื่อแบบบันทึก ISMS-3FM-012 ถูกกรอกเนื้อหาแล้ว (ใช้ตัดสินป้ายปุ่ม บันทึก/แก้ไข) */
    private Boolean standardRecordFilled;
}
