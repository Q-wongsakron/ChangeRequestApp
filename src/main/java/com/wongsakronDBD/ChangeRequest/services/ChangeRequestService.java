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
    ChangeRequestResponseDto classify(UUID id, ChangeRequestClassifyDto dto, User currentUser);

    List<ChangeRequestResponseDto> getByRequester(User requester);

    // แบบแบ่งหน้า + กรองตามสถานะ (status = null คือทั้งหมด)
    org.springframework.data.domain.Page<ChangeRequestResponseDto> getByRequester(
            User requester, com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus status,
            org.springframework.data.domain.Pageable pageable);
    List<ChangeRequestResponseDto> getMyTasks(User currentUser);

    ImpactAnalysisResponseDto submitImpactAnalysis(UUID changeRequestId, ImpactAnalysisDto dto, User currentUser);
    ImpactAnalysisResponseDto getImpactAnalysis(UUID changeRequestId);

    List<StatusHistoryResponseDto> getStatusHistory(UUID changeRequestId);

    // ช่วงเฝ้าระวัง (MONITORING): บันทึกผลการเฝ้าระวัง / พบปัญหาแล้วส่งกลับดำเนินการใหม่
    ChangeRequestResponseDto logMonitoring(UUID id, MonitoringLogDto dto, User currentUser);
    ChangeRequestResponseDto reportMonitoringIssue(UUID id, MonitoringLogDto dto, User currentUser);

    // คัดลอกคำร้องเดิมเป็นคำร้องใหม่ (DRAFT) ให้ผู้ใช้ปัจจุบันเป็นเจ้าของ
    ChangeRequestResponseDto cloneAsNew(UUID id, User currentUser);

    // ใช้ตรวจสิทธิ์การมองเห็นคำร้อง (เจ้าของ/ผู้รับผิดชอบ/เจ้าของระบบ/CAB/Change Manager/Admin)
    boolean canView(UUID changeRequestId, User user);

    ChangeRequestResponseDto assignAssignee(UUID changeRequestId, AssignAssigneeDto dto, User currentUser);

    ApprovalResponseDto decide(UUID id, ApprovalDecisionDto dto, User currentUser);
    List<ApprovalResponseDto> getApprovalHistory(UUID id);

    ExecutionResultResponseDto submitExecutionResult(UUID id, ExecutionResultDto dto, User currentUser);
    List<ExecutionResultResponseDto> getExecutionHistory(UUID id);

    ChangeRequestResponseDto close(UUID id, ChangeRequestCloseDto dto, User currentUser);
    ChangeRequestResponseDto cancel(UUID id, User currentUser);

    ChangeRequestResponseDto acknowledge(UUID id, User CurrentUser);

    ChangeRequestResponseDto retry(UUID id, User currentUser);


    ChangeRequestResponseDto resubmit(UUID id, ChangeRequestSubmitDto dto, User currentUser);
}
