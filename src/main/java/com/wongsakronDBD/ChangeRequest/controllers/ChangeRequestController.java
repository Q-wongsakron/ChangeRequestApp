package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeMeetingService;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import jakarta.validation.Valid;
import lombok.Getter;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/change-requests")
public class ChangeRequestController {

    private final ChangeRequestService changeRequestService;
    // ควรแยกไหม
    private final UserRepository userRepository;
    private final ChangeMeetingService changeMeetingService;


    public ChangeRequestController(ChangeRequestService changeRequestService, UserRepository userRepository,
                                   ChangeMeetingService changeMeetingService) {
        this.changeRequestService = changeRequestService;
        this.userRepository = userRepository;
        this.changeMeetingService = changeMeetingService;

    }

    @PostMapping
    public ResponseEntity<ChangeRequestResponseDto> create(
            @Valid @RequestBody ChangeRequestCreateDto dto,
            @AuthenticationPrincipal UserDetails userDetails
            ) {

        User currentUser = userRepository.findByUsername(userDetails.getUsername()).orElseThrow();
            return ResponseEntity.ok(changeRequestService.createDraft(dto,currentUser));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ChangeRequestResponseDto> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
            ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.getById(id, currentUser));
    }

    @GetMapping
    public ResponseEntity<org.springframework.data.domain.Page<ChangeRequestResponseDto>> myRequests(
            @RequestParam(required = false) com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(changeRequestService.getByRequester(currentUser, status, pageable));
    }

    @GetMapping("/my-tasks")
    public ResponseEntity<List<ChangeRequestResponseDto>> myTasks(
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.getMyTasks(currentUser));
    }

    // หน้า "ติดตามการดำเนินงาน" (read-only) — คำร้องที่เคยดำเนินการ/อนุมัติ/ลงนาม หรือเคยถูกมอบหมาย
    @GetMapping("/tracking")
    public ResponseEntity<List<TrackingItemDto>> myTracking(
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.getMyTracking(currentUser));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ChangeRequestResponseDto> update(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeRequestUpdateDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.update(id, dto, currentUser));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ChangeRequestResponseDto> submit(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeRequestSubmitDto dto,
            @AuthenticationPrincipal UserDetails userDetails
            ){

        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.submit(id, dto, currentUser));

    }

    @PostMapping("/{id}/initial-decision")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER','CHANGE_MANAGER')")
    public ResponseEntity<ChangeRequestResponseDto> initialDecision(
            @PathVariable UUID id,
            @Valid @RequestBody InitialDecisionDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.initialDecision(id, dto, currentUser));
    }

    @PostMapping("/{id}/classify")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER','CHANGE_MANAGER')")
    public ResponseEntity<ChangeRequestResponseDto> classify(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeRequestClassifyDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.classify(id, dto, currentUser));
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
    }

    @PostMapping("/{id}/system-analysis")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER', 'CHANGE_MANAGER')")
    public ResponseEntity<ImpactAnalysisResponseDto> submitImpactAnalysis(
            @PathVariable UUID id,
            @Valid @RequestBody ImpactAnalysisDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.submitImpactAnalysis(id,dto, currentUser));
    }

    @GetMapping("/{id}/system-analysis")
    public ResponseEntity<ImpactAnalysisResponseDto> getImpactAnalysis(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        return ResponseEntity.ok(changeRequestService.getImpactAnalysis(id, getCurrentUser(userDetails)));
    }

    // Change Manager ลงนามทบทวนผลการวิเคราะห์ผลกระทบ (หน้า 2 ส่วน ข.)
    @PostMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('CHANGE_MANAGER','ADMIN')")
    public ResponseEntity<ImpactAnalysisResponseDto> reviewImpactAnalysis(
            @PathVariable UUID id,
            @RequestBody ReviewImpactAnalysisDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.reviewImpactAnalysis(id, dto, currentUser));
    }

    // การจัดประชุมสรุปผล (หน้า 3 "ถ้ามี") — สร้าง/แก้ไข (1:1)
    @PostMapping("/{id}/meeting")
    public ResponseEntity<ChangeMeetingResponseDto> upsertMeeting(
            @PathVariable UUID id,
            @RequestBody ChangeMeetingDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeMeetingService.upsert(id, dto, currentUser));
    }

    @GetMapping("/{id}/meeting")
    public ResponseEntity<ChangeMeetingResponseDto> getMeeting(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeMeetingService.get(id, currentUser));
    }

    // Alias used by the web UI sections
    @GetMapping("/{id}/impact-analysis")
    public ResponseEntity<ImpactAnalysisResponseDto> getImpactAnalysisAlias(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        return ResponseEntity.ok(changeRequestService.getImpactAnalysis(id, getCurrentUser(userDetails)));
    }

    @GetMapping("/{id}/status-history")
    public ResponseEntity<List<StatusHistoryResponseDto>> getStatusHistory(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(changeRequestService.getStatusHistory(id, getCurrentUser(userDetails)));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER','CHANGE_MANAGER','ADMIN')")
    public ResponseEntity<ChangeRequestResponseDto> assign(
            @PathVariable UUID id,
            @Valid @RequestBody AssignAssigneeDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.assignAssignee(id, dto, currentUser));
    }

    @PostMapping("/{id}/decide")
    @PreAuthorize("hasAnyRole('SERVICE_OWNER','CAB','SYSTEM_OWNER','CHANGE_MANAGER')")
    public ResponseEntity<ApprovalResponseDto> decide(
            @PathVariable UUID id,
            @Valid @RequestBody ApprovalDecisionDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.decide(id, dto, currentUser));
    }

    @GetMapping("/{id}/approvals")
    public ResponseEntity<List<ApprovalResponseDto>> getApprovalHistory(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails){
        return ResponseEntity.ok(changeRequestService.getApprovalHistory(id, getCurrentUser(userDetails)));
    }

    @PostMapping("/{id}/execution-result")
    @PreAuthorize("hasAnyRole('ASSIGNEE', 'CHANGE_MANAGER')")
    public ResponseEntity<ExecutionResultResponseDto> submitExecutionResult(
            @PathVariable UUID id,
            @Valid @RequestBody ExecutionResultDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.submitExecutionResult(id, dto, currentUser));
    }

    @GetMapping("/{id}/execution-result")
    public ResponseEntity<List<ExecutionResultResponseDto>> getExecutionHistory(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        return ResponseEntity.ok(changeRequestService.getExecutionHistory(id, getCurrentUser(userDetails)));
    }

    // Alias used by the web UI sections
    @GetMapping("/{id}/execution-results")
    public ResponseEntity<List<ExecutionResultResponseDto>> getExecutionHistoryAlias(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        return ResponseEntity.ok(changeRequestService.getExecutionHistory(id, getCurrentUser(userDetails)));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('ASSIGNEE','ADMIN')")
    public ResponseEntity<ChangeRequestResponseDto> close(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeRequestCloseDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
      User currentUser = getCurrentUser(userDetails);
      return ResponseEntity.ok(changeRequestService.close(id, dto, currentUser));
    }

    @PostMapping("/{id}/monitoring-log")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER','ASSIGNEE','CHANGE_MANAGER')")
    public ResponseEntity<ChangeRequestResponseDto> logMonitoring(
            @PathVariable UUID id,
            @RequestBody MonitoringLogDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.logMonitoring(id, dto, currentUser));
    }

    @PostMapping("/{id}/monitoring-issue")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER','CHANGE_MANAGER')")
    public ResponseEntity<ChangeRequestResponseDto> reportMonitoringIssue(
            @PathVariable UUID id,
            @RequestBody MonitoringLogDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.reportMonitoringIssue(id, dto, currentUser));
    }

    @PostMapping("/{id}/clone")
    public ResponseEntity<ChangeRequestResponseDto> clone(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.cloneAsNew(id, currentUser));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ChangeRequestResponseDto> cancel(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.cancel(id, currentUser));
    }

    @PostMapping("/{id}/acknowledge")
    @PreAuthorize("hasAnyRole('SERVICE_OWNER', 'SYSTEM_OWNER')")
    public ResponseEntity<ChangeRequestResponseDto> acknowledge(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.acknowledge(id, currentUser));
    }

    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAnyRole('ASSIGNEE', 'SYSTEM_OWNER', 'CHANGE_MANAGER')")
    public ResponseEntity<ChangeRequestResponseDto> retry(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.retry(id, currentUser));
    }

    @PostMapping("/{id}/resubmit")
    public ResponseEntity<ChangeRequestResponseDto> resubmit(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeRequestSubmitDto dto,
            @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.resubmit(id, dto, currentUser));
    }
}
