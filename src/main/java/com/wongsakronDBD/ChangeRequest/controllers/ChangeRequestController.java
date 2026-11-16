package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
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


    public ChangeRequestController(ChangeRequestService changeRequestService, UserRepository userRepository) {
        this.changeRequestService = changeRequestService;
        this.userRepository = userRepository;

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
            @PathVariable UUID id
    ){
        return ResponseEntity.ok(changeRequestService.getImpactAnalysis(id));
    }

    // Alias used by the web UI sections
    @GetMapping("/{id}/impact-analysis")
    public ResponseEntity<ImpactAnalysisResponseDto> getImpactAnalysisAlias(
            @PathVariable UUID id
    ){
        return ResponseEntity.ok(changeRequestService.getImpactAnalysis(id));
    }

    @GetMapping("/{id}/status-history")
    public ResponseEntity<List<StatusHistoryResponseDto>> getStatusHistory(@PathVariable UUID id) {
        return ResponseEntity.ok(changeRequestService.getStatusHistory(id));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('SERVICE_OWNER')")
    public ResponseEntity<ChangeRequestResponseDto> assign(
            @PathVariable UUID id,
            @Valid @RequestBody AssignAssigneeDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.assignAssignee(id, dto, currentUser));
    }

    @PostMapping("/{id}/decide")
    @PreAuthorize("hasAnyRole('SERVICE_OWNER','CAB')")
    public ResponseEntity<ApprovalResponseDto> decide(
            @PathVariable UUID id,
            @Valid @RequestBody ApprovalDecisionDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.decide(id, dto, currentUser));
    }

    @GetMapping("/{id}/approvals")
    public ResponseEntity<List<ApprovalResponseDto>> getApprovalHistory(@PathVariable UUID id){
        return ResponseEntity.ok(changeRequestService.getApprovalHistory(id));
    }

    @PostMapping("/{id}/execution-result")
    @PreAuthorize("hasRole('ASSIGNEE')")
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
            @PathVariable UUID id
    ){
        return ResponseEntity.ok(changeRequestService.getExecutionHistory(id));
    }

    // Alias used by the web UI sections
    @GetMapping("/{id}/execution-results")
    public ResponseEntity<List<ExecutionResultResponseDto>> getExecutionHistoryAlias(
            @PathVariable UUID id
    ){
        return ResponseEntity.ok(changeRequestService.getExecutionHistory(id));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('SYSTEM_OWNER')")
    public ResponseEntity<ChangeRequestResponseDto> close(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeRequestCloseDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
      User currentUser = getCurrentUser(userDetails);
      return ResponseEntity.ok(changeRequestService.close(id, dto, currentUser));
    }

    @PostMapping("/{id}/monitoring-log")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER','ASSIGNEE')")
    public ResponseEntity<ChangeRequestResponseDto> logMonitoring(
            @PathVariable UUID id,
            @RequestBody MonitoringLogDto dto,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.logMonitoring(id, dto, currentUser));
    }

    @PostMapping("/{id}/monitoring-issue")
    @PreAuthorize("hasRole('SYSTEM_OWNER')")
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
    @PreAuthorize("hasRole('SERVICE_OWNER')")
    public ResponseEntity<ChangeRequestResponseDto> acknowledge(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        User currentUser = getCurrentUser(userDetails);
        return ResponseEntity.ok(changeRequestService.acknowledge(id, currentUser));
    }

    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAnyRole('ASSIGNEE', 'SYSTEM_OWNER')")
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
