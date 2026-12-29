package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.RollbackRequestService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Rollback Request = เปิดคำร้องกู้คืนใหม่ ในกรณีพบปัญหาหลังคำร้องเดิมถูกปิดไปแล้ว (CLOSED_SUCCESS)
 * คนละกรณีกับ rollback ที่เกิดระหว่าง Execute ซึ่งบันทึกใน execution_results.rollbackPerformed
 */
@RestController
@RequestMapping("/rollback-requests")
public class RollbackRequestController {

    private final RollbackRequestService rollbackRequestService;
    private final UserRepository userRepository;

    public RollbackRequestController(RollbackRequestService rollbackRequestService, UserRepository userRepository) {
        this.rollbackRequestService = rollbackRequestService;
        this.userRepository = userRepository;
    }

    private User current(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ASSIGNEE','SYSTEM_OWNER','CHANGE_MANAGER','ADMIN')")
    public ResponseEntity<RollbackRequestResponseDto> create(
            @Valid @RequestBody RollbackRequestDto dto,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(rollbackRequestService.create(dto, current(userDetails)));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ASSIGNEE','SYSTEM_OWNER','CHANGE_MANAGER')")
    public ResponseEntity<RollbackRequestResponseDto> updateStatus(
            @PathVariable UUID id,
            @RequestParam RollbackStatus status,
            @RequestParam(required = false) String resultNote,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(rollbackRequestService.updateStatus(id, status, resultNote, current(userDetails)));
    }

    @GetMapping("/by-change-request/{changeRequestId}")
    public ResponseEntity<List<RollbackRequestResponseDto>> getByChangeRequest(
            @PathVariable UUID changeRequestId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(rollbackRequestService.getByChangeRequest(changeRequestId, current(userDetails)));
    }
}
