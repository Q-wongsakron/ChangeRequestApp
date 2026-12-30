package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.Approvals;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public interface ChangeRequestService {

    ChangeRequestResponseDto createDraft(ChangeRequestCreateDto dto, User currentUser);
    ChangeRequestResponseDto getById(UUID id, User currentUser);
    ChangeRequestResponseDto update(UUID id, ChangeRequestUpdateDto dto, User currentUser);
    ChangeRequestResponseDto submit(UUID id, ChangeRequestSubmitDto dto,User currentUser);
    // หมายเหตุ: ขั้น "classify" ถูกยุบรวมเข้ากับ submitImpactAnalysis (System Owner จัดระดับ + วิเคราะห์ผลกระทบในขั้นเดียว)

    // พิจารณารับคำร้องเบื้องต้น (Initial Approval): SUBMITTED → (APPROVE) คงสถานะ / (REJECT) → REJECTED
    ChangeRequestResponseDto initialDecision(UUID id, InitialDecisionDto dto, User currentUser);

    List<ChangeRequestResponseDto> getByRequester(User requester);

    // แบบแบ่งหน้า + กรองตามสถานะ (status = null คือทั้งหมด)
    org.springframework.data.domain.Page<ChangeRequestResponseDto> getByRequester(
            User requester, com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus status,
            org.springframework.data.domain.Pageable pageable);
    List<ChangeRequestResponseDto> getMyTasks(User currentUser);

    // หน้า "ติดตามการดำเนินงาน" (read-only): คำร้องที่เคยดำเนินการ/อนุมัติ/ลงนาม หรือเคยถูกมอบหมาย
    List<TrackingItemDto> getMyTracking(User currentUser);

    ImpactAnalysisResponseDto submitImpactAnalysis(UUID changeRequestId, ImpactAnalysisDto dto, User currentUser);
    ImpactAnalysisResponseDto getImpactAnalysis(UUID changeRequestId, User currentUser);

    // Change Manager ลงนามทบทวนผลการวิเคราะห์ผลกระทบ (หน้า 2 ส่วน ข.)
    ImpactAnalysisResponseDto reviewImpactAnalysis(UUID changeRequestId, ReviewImpactAnalysisDto dto, User currentUser);

    List<StatusHistoryResponseDto> getStatusHistory(UUID changeRequestId, User currentUser);

    // ช่วงเฝ้าระวัง (MONITORING): บันทึกผลการเฝ้าระวัง / พบปัญหาแล้วส่งกลับดำเนินการใหม่
    ChangeRequestResponseDto logMonitoring(UUID id, MonitoringLogDto dto, User currentUser);
    ChangeRequestResponseDto reportMonitoringIssue(UUID id, MonitoringLogDto dto, User currentUser);

    // คัดลอกคำร้องเดิมเป็นคำร้องใหม่ (DRAFT) ให้ผู้ใช้ปัจจุบันเป็นเจ้าของ
    ChangeRequestResponseDto cloneAsNew(UUID id, User currentUser);

    // ใช้ตรวจสิทธิ์การมองเห็นคำร้อง (เจ้าของ/ผู้รับผิดชอบ/เจ้าของระบบ/CAB/Change Manager/Admin)
    boolean canView(UUID changeRequestId, User user);

    // ----- หน้า "รายงานย้อนหลัง / ออดิท" (read-only, ภาพรวมทั้งองค์กร; เฉพาะ 5 บทบาท ไม่รวม Requester) -----
    org.springframework.data.domain.Page<AuditItemDto> getAuditList(AuditFilterDto filter,
            org.springframework.data.domain.Pageable pageable, User currentUser);

    List<AuditGroupDto> getAuditGroups(AuditFilterDto filter, String groupBy, User currentUser);

    AuditSummaryDto getAuditSummary(AuditFilterDto filter, User currentUser);

    AuditPreviewDto getAuditPreview(UUID id, User currentUser);

    // รายการทั้งหมดตามตัวกรอง (ไม่แบ่งหน้า) — สำหรับ export รายงาน
    List<AuditItemDto> getAllAuditItems(AuditFilterDto filter, User currentUser);

    // รายละเอียดแบบเต็ม (สำหรับ Excel) — ข้อมูลผลวิเคราะห์/ผู้ลงนาม/วันที่แต่ละขั้น
    List<AuditExportRow> getAuditExportRows(AuditFilterDto filter, User currentUser);

    // เข้าถึงเอกสาร/รายงานย้อนหลังของ CR ใดก็ได้: 5 บทบาท (ไม่รวม Requester)
    boolean canAccessAudit(User user);

    // System Owner ที่ถูกมอบหมาย (ระบบ+สายตรงกับ CR) หรือไม่ — ใช้กับ Standard Change
    boolean isAssignedSystemOwner(UUID changeRequestId, User user);

    ChangeRequestResponseDto assignAssignee(UUID changeRequestId, AssignAssigneeDto dto, User currentUser);

    ApprovalResponseDto decide(UUID id, ApprovalDecisionDto dto, User currentUser);
    List<ApprovalResponseDto> getApprovalHistory(UUID id, User currentUser);

    ExecutionResultResponseDto submitExecutionResult(UUID id, ExecutionResultDto dto, User currentUser);
    List<ExecutionResultResponseDto> getExecutionHistory(UUID id, User currentUser);

    ChangeRequestResponseDto close(UUID id, ChangeRequestCloseDto dto, User currentUser);
    ChangeRequestResponseDto cancel(UUID id, User currentUser);

    /** [ADMIN] แก้รหัสคำร้อง (change id) — ไม่กระทบสถานะ/flow */
    ChangeRequestResponseDto editCode(UUID id, com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeCodeUpdateDto dto, User currentUser);

    ChangeRequestResponseDto acknowledge(UUID id, com.wongsakronDBD.ChangeRequest.domain.dtos.AcknowledgeDto dto, User currentUser);

    ChangeRequestResponseDto retry(UUID id, User currentUser);


    ChangeRequestResponseDto resubmit(UUID id, ChangeRequestSubmitDto dto, User currentUser);
}
